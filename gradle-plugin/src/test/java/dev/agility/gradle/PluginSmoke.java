package dev.agility.gradle;

import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testfixtures.ProjectBuilder;

public final class PluginSmoke {
    private PluginSmoke() {}
    public static void main(String[] arguments) throws Exception {
        Path directory = Files.createTempDirectory("agility-plugin-test-");
        var project = ProjectBuilder.builder().withProjectDir(directory.toFile()).build();
        project.setVersion("1.2.3");
        project.getPluginManager().apply(AgilityPlugin.class);
        var extension = project.getExtensions().getByType(AgilityExtension.class);
        extension.getHomeDirectory().set(Path.of(arguments[0]).toFile());
        extension.getModId().set("plugin_test"); extension.getEntrypoint().set("example.TestMod");
        var descriptor = project.getTasks().getByName("generateAgilityDescriptor");
        for (var action : descriptor.getActions()) { action.execute(descriptor); }
        String result = Files.readString(directory.resolve("build/generated/agility/agility.mod.properties"));
        if (!result.contains("namespace=named") || !result.contains("version=1.2.3")) { throw new AssertionError(result); }
        project.getTasks().getByName("remapAgilityJar");
        project.getTasks().getByName("prepareAgility");
        for (String name : new String[]{"runClient", "debugClient"}) {
            var task = (org.gradle.api.tasks.Exec) project.getTasks().getByName(name);
            task.getActions().getFirst().execute(task);
            if (task.getCommandLine().stream().noneMatch(value -> value.endsWith("dev_client.py"))) { throw new AssertionError(task.getCommandLine()); }
            if (name.equals("debugClient") && !task.getCommandLine().contains("--debug")) { throw new AssertionError(task.getCommandLine()); }
        }
        extension.getEnvironment().set("server");
        for (var action : descriptor.getActions()) { action.execute(descriptor); }
        result = Files.readString(directory.resolve("build/generated/agility/agility.mod.properties"));
        if (!result.contains("environment=server")) { throw new AssertionError(result); }
        var remap = (org.gradle.api.tasks.Exec) project.getTasks().getByName("remapAgilityJar");
        remap.getActions().getFirst().execute(remap);
        if (!remap.getCommandLine().contains("--server")) { throw new AssertionError(remap.getCommandLine()); }
        for (String name : new String[]{"runServer", "debugServer"}) {
            var task = (org.gradle.api.tasks.Exec) project.getTasks().getByName(name);
            task.getActions().getFirst().execute(task);
            if (task.getCommandLine().stream().noneMatch(value -> value.endsWith("dev_server.py"))) { throw new AssertionError(task.getCommandLine()); }
            if (name.equals("debugServer") && !task.getCommandLine().contains("--debug")) { throw new AssertionError(task.getCommandLine()); }
        }
        System.out.println("Gradle plugin applied, client and server descriptors generated and prepare/remap/run/debug tasks configured");
        System.exit(0);
    }
}
