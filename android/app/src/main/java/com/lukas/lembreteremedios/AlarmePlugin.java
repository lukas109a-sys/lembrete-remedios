package com.lukas.lembreteremedios;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Ponte entre a página (JavaScript) e o AlarmManager do Android.
 * A página chama Capacitor.Plugins.AlarmeRemedio.scheduleAlarm(...) etc.
 */
@CapacitorPlugin(name = "AlarmeRemedio")
public class AlarmePlugin extends Plugin {

    @PluginMethod
    public void scheduleAlarm(PluginCall call) {
        String id = call.getString("id");
        Long time = call.getLong("time");
        String med = call.getString("med");
        String dose = call.getString("dose");
        if (id == null || time == null) {
            call.reject("id e time são obrigatórios");
            return;
        }
        AlarmScheduler.schedule(getContext(), id, time,
                med == null ? "" : med,
                dose == null ? "" : dose);
        call.resolve();
    }

    @PluginMethod
    public void cancelAlarm(PluginCall call) {
        String id = call.getString("id");
        if (id != null) AlarmScheduler.cancel(getContext(), id);
        call.resolve();
    }

    @PluginMethod
    public void cancelAllAlarms(PluginCall call) {
        AlarmScheduler.cancelAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void getPendingAction(PluginCall call) {
        JSObject r = new JSObject();
        r.put("action", AlarmScheduler.getAcaoPendente(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void clearPendingAction(PluginCall call) {
        AlarmScheduler.limparAcaoPendente(getContext());
        call.resolve();
    }
}
