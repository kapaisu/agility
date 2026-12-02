package dev.agility.example;

import dev.agility.api.AgilityMod;
import dev.agility.api.ModContext;
import dev.agility.api.transform.AgilityBootstrap;
import dev.agility.api.transform.BootstrapContext;
import dev.agility.api.transform.HookPoint;

/** A native Agility mod: no polling every frame for work that only needs to happen once a second. */
public final class ExampleMod implements AgilityMod, AgilityBootstrap {
    private long periodicUpdates;
    private static long completedFrames;

    @Override public void onBootstrap(BootstrapContext context) {
        if (Boolean.getBoolean("agility.verifyAdvancedHooks")) {
            context.inject("verify-cancellation-frames", context.resolveMethod("client.frame"), call -> {});
            context.modifyArgument("verify-argument-frames", context.resolveMethod("client.frame"), 0, value -> value);
            context.capture("verify-entry-locals", context.resolveMethod("client.frame"),
                    dev.agility.api.transform.InjectionSite.head(),
                    java.util.List.of(new dev.agility.api.transform.LocalCapture(0, "Ljava/lang/Object;"),
                            new dev.agility.api.transform.LocalCapture(1, "Z")), call -> {});
            context.hook("verify-tail", context.resolveMethod("client.frame"), dev.agility.api.transform.InjectionSite.tail(), () -> {});
            context.redirect("verify-instruction-redirect", context.resolveMethod("client.frame"),
                    dev.agility.api.transform.InjectionSite.invoke(new dev.agility.api.transform.MethodTarget("java.lang.Thread", "yield", "()V")),
                    call -> null);
        }
        context.hook("observe-frame", context.resolveMethod("client.frame"), HookPoint.RETURN, () -> completedFrames++);
    }

    @Override public void onInitialize(ModContext context) {
        System.out.println("[Agility Example] Loaded on " + Thread.currentThread().getName());
        context.everyTicks("periodic-update", 20, tick -> {
            periodicUpdates++;
            if (periodicUpdates == 1) {
                System.out.println("[Agility Example] First periodic update at client tick " + tick
                        + "; developer hook observed " + completedFrames + " frames");
            }
        });
    }
}
