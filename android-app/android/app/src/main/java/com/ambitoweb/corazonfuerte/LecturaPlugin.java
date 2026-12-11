package com.ambitoweb.corazonfuerte;

import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* Lectura (v1.95, solo nativa) — «Escuchar» dentro de la app de Android.

   En el navegador el botón «Escuchar» usa speechSynthesis, pero el
   WebView de Android no lo tiene (comprobado en el Poco X3 de Pedro):
   en la app el botón avisaba «Este móvil no puede leer en voz alta» y
   no leía nada.

   Este complemento local lee el texto con el motor de voz del propio
   móvil (android.speech.tts.TextToSpeech, normalmente el de Google,
   que ya trae voz en español). Se inicializa la primera vez que se
   pulsa «Escuchar», no al abrir la app. leer({texto}) devuelve una
   promesa que se resuelve cuando termina de hablar (o cuando se para)
   y se rechaza si el móvil no tiene motor de voz o no tiene voz en
   español, para que el JavaScript avise con honestidad. parar()
   detiene la lectura en curso.

   Las respuestas largas se parten por frases: el motor tiene un máximo
   de caracteres por utterance y speak() falla si se supera.

   Sin permisos nuevos: la voz es del motor TTS del sistema. */
@CapacitorPlugin(name = "Lectura")
public class LecturaPlugin extends Plugin {

    private TextToSpeech tts;
    private boolean ttsListo = false;
    private boolean ttsFallo = false;
    private PluginCall llamadaPendiente;
    private String textoPendiente;
    private final List<String> utterancesPendientes = new ArrayList<>();
    private int contador = 0;

    @PluginMethod
    public void leer(PluginCall call) {
        String texto = call.getString("texto", "");
        if (texto == null || texto.trim().isEmpty()) {
            call.resolve();
            return;
        }
        synchronized (this) {
            if (ttsFallo) {
                call.reject("sin voz en español");
                return;
            }
            /* Si había una lectura en curso, su promesa se resuelve ya:
               la nueva la sustituye (QUEUE_FLUSH corta la anterior). */
            resolverPendiente();
            llamadaPendiente = call;
            textoPendiente = texto;
            if (ttsListo) {
                hablarPendiente();
                return;
            }
            if (tts != null) {
                return; /* inicializando: onInit hablará al estar listo */
            }
            tts = new TextToSpeech(getContext(), new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    synchronized (LecturaPlugin.this) {
                        if (status != TextToSpeech.SUCCESS || tts == null) {
                            fallarPendiente();
                            return;
                        }
                        int r = tts.setLanguage(new Locale("es", "ES"));
                        if (r == TextToSpeech.LANG_MISSING_DATA
                                || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            r = tts.setLanguage(new Locale("es"));
                        }
                        if (r == TextToSpeech.LANG_MISSING_DATA
                                || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            fallarPendiente();
                            return;
                        }
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override
                            public void onStart(String utteranceId) {
                            }

                            @Override
                            public void onDone(String utteranceId) {
                                synchronized (LecturaPlugin.this) {
                                    if (!utterancesPendientes.contains(utteranceId)) {
                                        return; /* de una lectura ya sustituida */
                                    }
                                    utterancesPendientes.remove(utteranceId);
                                    if (utterancesPendientes.isEmpty()) {
                                        resolverPendiente();
                                    }
                                }
                            }

                            @Override
                            public void onError(String utteranceId) {
                                synchronized (LecturaPlugin.this) {
                                    if (!utterancesPendientes.contains(utteranceId)) {
                                        return;
                                    }
                                    utterancesPendientes.clear();
                                    rechazarPendiente();
                                }
                            }

                            @Override
                            public void onStop(String utteranceId, boolean interrupted) {
                                synchronized (LecturaPlugin.this) {
                                    if (!utterancesPendientes.contains(utteranceId)) {
                                        return;
                                    }
                                    utterancesPendientes.clear();
                                    resolverPendiente();
                                }
                            }
                        });
                        ttsListo = true;
                        hablarPendiente();
                    }
                }
            });
        }
    }

    @PluginMethod
    public void parar(PluginCall call) {
        synchronized (this) {
            if (tts != null) {
                tts.stop();
            }
            utterancesPendientes.clear();
            resolverPendiente();
        }
        call.resolve();
    }

    /* Debe llamarse con el cerrojo cogido. */
    private void hablarPendiente() {
        if (llamadaPendiente == null || textoPendiente == null || tts == null) {
            return;
        }
        List<String> trozos = trocear(textoPendiente);
        textoPendiente = null;
        utterancesPendientes.clear();
        boolean primero = true;
        for (String trozo : trozos) {
            String id = "lectura-" + (++contador);
            int modo = primero ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
            primero = false;
            int r = tts.speak(trozo, modo, new Bundle(), id);
            if (r == TextToSpeech.ERROR) {
                utterancesPendientes.clear();
                rechazarPendiente();
                return;
            }
            utterancesPendientes.add(id);
        }
        if (utterancesPendientes.isEmpty()) {
            resolverPendiente();
        }
    }

    /* Debe llamarse con el cerrojo cogido. */
    private void resolverPendiente() {
        if (llamadaPendiente != null) {
            PluginCall c = llamadaPendiente;
            llamadaPendiente = null;
            textoPendiente = null;
            c.resolve();
        }
    }

    /* Debe llamarse con el cerrojo cogido. */
    private void rechazarPendiente() {
        if (llamadaPendiente != null) {
            PluginCall c = llamadaPendiente;
            llamadaPendiente = null;
            textoPendiente = null;
            c.reject("sin voz en español");
        }
    }

    /* Debe llamarse con el cerrojo cogido. */
    private void fallarPendiente() {
        ttsFallo = true;
        rechazarPendiente();
    }

    /* El motor TTS tiene un máximo de caracteres por utterance
       (TextToSpeech.getMaxSpeechInputLength, unos 4000): las respuestas
       largas se parten por frases y se encolan en orden. */
    private List<String> trocear(String texto) {
        int max = 3000;
        try {
            int limite = TextToSpeech.getMaxSpeechInputLength();
            if (limite > 0) {
                max = Math.min(max, limite - 100);
            }
        } catch (Exception e) {
            /* se queda el máximo por defecto */
        }
        List<String> trozos = new ArrayList<>();
        String resto = texto.trim();
        while (resto.length() > max) {
            int corte = resto.lastIndexOf(". ", max);
            if (corte < max / 2) {
                corte = resto.lastIndexOf(' ', max);
            }
            if (corte <= 0) {
                corte = max;
            } else {
                corte = corte + 1; /* la frase queda con su punto */
            }
            trozos.add(resto.substring(0, corte).trim());
            resto = resto.substring(corte).trim();
        }
        if (!resto.isEmpty()) {
            trozos.add(resto);
        }
        return trozos;
    }

    @Override
    protected void handleOnDestroy() {
        synchronized (this) {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
                tts = null;
            }
            ttsListo = false;
            utterancesPendientes.clear();
            resolverPendiente();
        }
        super.handleOnDestroy();
    }
}
