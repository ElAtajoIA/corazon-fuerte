package com.ambitoweb.corazonfuerte;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        /* v1.63: complemento local VozDirecta (dictado por voz directo con
           RecognizerIntent). Se registra aquí, antes de crear el puente,
           porque no vive en node_modules: es una clase del propio módulo
           de la app y sobrevive a `npx cap sync` y a las recompilaciones.
           v1.93: complemento local Agenda («Elegir de la agenda» para el
           contacto de emergencia, con el selector de contactos del
           sistema; sin permiso READ_CONTACTS).
           v1.95: complemento local Lectura («Escuchar» con el motor de
           voz del móvil; el WebView no tiene speechSynthesis).
           v1.23: complemento local Compartir (selector de apps del
           sistema al compartir la app; el WebView no lo abre). */
        registerPlugin(VozDirectaPlugin.class);
        registerPlugin(AgendaPlugin.class);
        registerPlugin(LecturaPlugin.class);
        registerPlugin(CompartirPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
