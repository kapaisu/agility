package dev.agility.loader;

import dev.agility.api.transform.FieldTarget;
import dev.agility.api.transform.MethodTarget;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberAccessTest {
    @Test void aliasesOnSubclassOwnersResolveInheritedMembers() throws Throwable {
        Object instance = Class.forName("transformfixture.TargetChild").getConstructor().newInstance();
        var field = MemberAccess.accessor(new FieldTarget("transformfixture.TargetChild", "secret", "I"));
        field.set(instance, 31); assertEquals(31, field.get(instance));
        var method = MemberAccess.invoker(new MethodTarget("transformfixture.TargetChild", "hidden", "(I)Ljava/lang/String;"));
        assertEquals("secret8", method.invoke(instance, 8));
    }
    @Test void privateStaticVolatileAndFinalFieldsHaveCorrectAccessSemantics() throws Exception {
        Object instance = Class.forName("transformfixture.Target").getConstructor().newInstance();
        var secret = MemberAccess.accessor(new FieldTarget("transformfixture.Target", "secret", "I"));
        assertEquals(7, secret.get(instance)); secret.set(instance, 15); assertEquals(15, secret.get(instance));
        var shared = MemberAccess.accessor(new FieldTarget("transformfixture.Target", "shared", "J"));
        shared.set(null, 22L); assertEquals(22L, shared.get(null));
        var locked = MemberAccess.accessor(new FieldTarget("transformfixture.Target", "locked", "I"));
        assertEquals(1, locked.get(instance)); assertThrows(IllegalArgumentException.class, () -> locked.set(instance, 2));
        var wrong = MemberAccess.accessor(new FieldTarget("transformfixture.Target", "secret", "J"));
        assertThrows(IllegalArgumentException.class, () -> wrong.get(instance));
    }

    @Test void privateMethodsInvokeAndPropagateTargetExceptions() throws Throwable {
        Object instance = Class.forName("transformfixture.Target").getConstructor().newInstance();
        var hidden = MemberAccess.invoker(new MethodTarget("transformfixture.Target", "hidden", "(I)Ljava/lang/String;"));
        assertEquals("secret12", hidden.invoke(instance, 12));
        var explode = MemberAccess.invoker(new MethodTarget("transformfixture.Target", "explode", "()V"));
        assertEquals("invoked failure", assertThrows(IllegalStateException.class, () -> explode.invoke(null)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> MemberAccess.accessor(new FieldTarget("java.lang.String", "value", "[B")));
    }
}
