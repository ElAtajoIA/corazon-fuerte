package com.ambitoweb.corazonfuerte;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

/* Agenda (v1.93, solo nativa) — «Elegir de la agenda» para el contacto
   de emergencia dentro de la app de Android.

   En el navegador el botón usa Contact Picker (navigator.contacts), pero
   el WebView de Android no lo tiene, así que en la app el botón se
   ocultaba y no había forma de elegir el contacto desde la agenda.

   Este complemento local lanza el selector de contactos del sistema con
   ACTION_PICK sobre los teléfonos de la agenda y devuelve el nombre y el
   número elegidos. No necesita el permiso READ_CONTACTS: con ACTION_PICK
   es el propio sistema quien enseña la agenda y entrega solo el contacto
   que el usuario toca, igual que la ventana de voz de VozDirecta. Por eso
   no se añade ningún permiso al manifiesto.

   Si el usuario cancela el selector, se resuelve vacío (nombre y
   teléfono en blanco) y el JavaScript no muestra ningún error. */
@CapacitorPlugin(name = "Agenda")
public class AgendaPlugin extends Plugin {

    @PluginMethod
    public void elegirContacto(PluginCall call) {
        Intent intent = new Intent(
            Intent.ACTION_PICK,
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        );
        try {
            startActivityForResult(call, intent, "elegirContactoResult");
        } catch (ActivityNotFoundException e) {
            call.reject("no disponible");
        }
    }

    @ActivityCallback
    private void elegirContactoResult(PluginCall call, ActivityResult result) {
        if (call == null) {
            return;
        }
        JSObject ret = new JSObject();
        ret.put("nombre", "");
        ret.put("telefono", "");
        if (result.getResultCode() != Activity.RESULT_OK
                || result.getData() == null
                || result.getData().getData() == null) {
            /* Cancelado o sin elección: vacío, sin error visible. */
            call.resolve(ret);
            return;
        }
        Uri uri = result.getData().getData();
        String[] columnas = new String[] {
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        try (Cursor cursor = bridge.getActivity().getContentResolver()
                .query(uri, columnas, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int iNombre = cursor.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
                int iNumero = cursor.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.NUMBER);
                if (iNombre >= 0 && !cursor.isNull(iNombre)) {
                    ret.put("nombre", cursor.getString(iNombre));
                }
                if (iNumero >= 0 && !cursor.isNull(iNumero)) {
                    ret.put("telefono", cursor.getString(iNumero));
                }
            }
            call.resolve(ret);
        } catch (Exception ex) {
            call.reject(ex.getMessage());
        }
    }
}
