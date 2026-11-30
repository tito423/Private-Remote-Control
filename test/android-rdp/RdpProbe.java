package app.privateserver.probe;

import android.app.Instrumentation;
import android.os.Bundle;

public final class RdpProbe extends Instrumentation {
    @Override public void onCreate(Bundle settings) { super.onCreate(settings); start(); }

    @Override public void onStart() {
        Bundle results = new Bundle();
        try {
            ClassLoader loader = getTargetContext().getClassLoader();
            Class<?> binding = Class.forName("com.freerdp.freerdpcore.services.LibFreeRDP",true,loader);
            boolean loaded = (Boolean) binding.getMethod("supported").invoke(null);
            if (!loaded) throw new IllegalStateException("FreeRDP native libraries did not load");
            Class<?> callbacks = Class.forName("com.freerdp.freerdpcore.services.LibFreeRDP$Callbacks",true,loader);
            Object handler = java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{callbacks},(instance,method,args) ->
                method.getReturnType() == boolean.class ? false : null);
            long handle = (Long) binding.getMethod("create",android.content.Context.class,callbacks).invoke(null,getTargetContext(),handler);
            if (handle == 0L) throw new IllegalStateException("Could not initialize a native session");
            binding.getMethod("close",long.class).invoke(null,handle);
            results.putString("stream","Native RDP session initialized and disposed successfully.");
            finish(android.app.Activity.RESULT_OK,results);
        } catch (Throwable error) {
            results.putString("stream","Native RDP check failed: " + error);
            finish(android.app.Activity.RESULT_CANCELED,results);
        }
    }
}
