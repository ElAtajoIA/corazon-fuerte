package com.ambitoweb.corazonfuerte;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/* Compartir (v1.23, solo nativa) — selector de apps del sistema para
   compartir Corazón Fuerte (WhatsApp, Telegram, correo...).

   Dentro del WebView, navigator.share no abre el selector de Android,
   así que compartir caía siempre a copiar el enlace. Este complemento
   local lanza ACTION_SEND de texto plano con el selector del sistema
   (Intent.createChooser), igual que cualquier app. No necesita ningún
   permiso en el manifiesto.

   El JavaScript manda titulo y texto completo, con los enlaces de
   Google Play y de la web dentro del texto. */
@CapacitorPlugin(name = "Compartir")
public class CompartirPlugin extends Plugin {

    @PluginMethod
    public void compartir(PluginCall call) {
        String titulo = call.getString("titulo", "Corazón Fuerte");
        String texto = call.getString("texto", "");
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, titulo);
        intent.putExtra(Intent.EXTRA_TEXT, texto);
        Intent selector = Intent.createChooser(intent, "Compartir Corazón Fuerte");
        try {
            getActivity().startActivity(selector);
            call.resolve();
        } catch (ActivityNotFoundException e) {
            call.reject("no disponible");
        }
    }
}
