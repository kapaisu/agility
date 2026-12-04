package dev.agility.gradle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.Directory;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.Exec;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.jvm.toolchain.JavaLanguageVersion;

public final class AgilityPlugin implements Plugin<Project> {
    @Override public void apply(Project project) {
        project.getPluginManager().apply("java-library");
        AgilityExtension extension = project.getExtensions().create("agility", AgilityExtension.class);
        extension.getJavaHome().convention(System.getProperty("java.home"));
        extension.getPython().convention("python3");
        extension.getMinecraftVersion().convention("26.3");
        extension.getModId().convention(project.getName().replace('-', '_'));
        extension.getEntrypoint().convention("");
        extension.getBootstrap().convention("");
        extension.getDependencies().convention("");
        extension.getRunDirectory().convention(project.getLayout().getProjectDirectory().dir("run"));
        extension.getDebugPort().convention(5005);
        extension.getDebugSuspend().convention(true);
        extension.getEnvironment().convention("client");
        extension.getAcceptEula().convention(false);
        extension.getServerDirectory().convention(project.getLayout().getProjectDirectory().dir("run-server"));
        Provider<Boolean> server = extension.getEnvironment().map(value -> {
            if (!value.equals("client") && !value.equals("server") && !value.equals("*")) {
                throw new GradleException("agility.environment must be client, server or *");
            }
            return value.equals("server");
        });
        Provider<Boolean> client = extension.getEnvironment().map(value -> value.equals("client"));
        project.getExtensions().getByType(JavaPluginExtension.class).getToolchain().getLanguageVersion()
                .convention(extension.getMinecraftVersion().map(version -> JavaLanguageVersion.of(version.startsWith("1.") ? 21 : 25)));
        Provider<Directory> home = extension.getHomeDirectory();
        Provider<Properties> sdk = home.map(directory -> {
            Properties metadata = new Properties();
            try (var input = Files.newInputStream(directory.file("gradle.properties").getAsFile().toPath())) {
                metadata.load(input);
            } catch (IOException exception) { throw new GradleException("Cannot read Agility SDK version", exception); }
            return metadata;
        });
        Provider<String> loaderVersion = sdk.map(metadata -> {
            String version = metadata.getProperty("agilityVersion");
            if (version == null || !version.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?")) {
                throw new GradleException("The Agility SDK has no valid agilityVersion");
            }
            return version;
        });
        TaskProvider<Exec> prepare = project.getTasks().register("prepareAgility", Exec.class, task -> {
            task.setGroup("agility");
            task.setDescription("Prepare the API, named game and pinned official mapping tools");
            task.getInputs().property("javaHome", extension.getJavaHome());
            task.getInputs().property("environment", extension.getEnvironment());
            task.getInputs().files(home.map(dir -> dir.dir("api/src/main")), home.map(dir -> dir.dir("tools")));
            task.getInputs().property("minecraft", extension.getMinecraftVersion());
            task.getOutputs().files(home.map(dir -> dir.file("api/build/libs/agility-api-" + loaderVersion.get() + ".jar")),
                    home.zip(extension.getMinecraftVersion(), (dir, version) -> dir.file("build/minecraft/" + version + "-client.classpath")));
            task.doFirst(ignored -> {
                var supported = java.util.List.of(sdk.get().getProperty("minecraftVersions", "").split(","));
                if (!supported.contains(extension.getMinecraftVersion().get())) {
                    throw new GradleException("Agility supports Minecraft " + String.join(", ", supported));
                }
                task.setWorkingDir(home.get().getAsFile());
                task.setCommandLine(extension.getPython().get(), home.get().file("tools/remap_mod.py").getAsFile().toString(),
                        "--prepare", "--java-home", extension.getJavaHome().get(), "--minecraft", extension.getMinecraftVersion().get());
                if (server.get()) { task.args("--server"); }
            });
        });
        project.getDependencies().add("compileOnly", project.files(home.map(dir -> dir.file("api/build/libs/agility-api-" + loaderVersion.get() + ".jar"))));
        project.getDependencies().add("compileOnly", project.files((java.util.concurrent.Callable<Object>) () -> {
            if (!server.get() && !client.get()) { return java.util.List.of(); }
            var list = home.get().file("build/minecraft/" + extension.getMinecraftVersion().get() + "-" + (server.get() ? "server" : "client")
                    + ".classpath").getAsFile().toPath();
            if (!Files.isRegularFile(list)) { return java.util.List.of(); }
            return Files.readAllLines(list).stream().filter(line -> !line.isBlank()).toList();
        }));
        project.getTasks().named("compileJava").configure(task -> task.dependsOn(prepare));
        Provider<Directory> generated = project.getLayout().getBuildDirectory().dir("generated/agility");
        TaskProvider<Task> descriptor = project.getTasks().register("generateAgilityDescriptor", task -> {
            task.setGroup("agility");
            task.getInputs().property("id", extension.getModId());
            task.getInputs().property("entrypoint", extension.getEntrypoint());
            task.getInputs().property("bootstrap", extension.getBootstrap());
            task.getInputs().property("minecraft", extension.getMinecraftVersion());
            task.getInputs().property("depends", extension.getDependencies());
            task.getInputs().property("environment", extension.getEnvironment());
            task.getInputs().property("version", project.provider(() -> project.getVersion().toString()));
            task.getOutputs().file(generated.map(dir -> dir.file("agility.mod.properties")));
            task.doLast(ignored -> {
                if (!extension.getModId().get().matches("[a-z][a-z0-9_-]{1,63}") || extension.getEntrypoint().get().isBlank()) {
                    throw new GradleException("Set agility.modId and agility.entrypoint to valid native mod values");
                }
                String text = "id=" + extension.getModId().get() + "\nversion=" + project.getVersion()
                        + "\napi=1\nnamespace=named\nenvironment=" + extension.getEnvironment().get()
                        + "\nminecraft=" + extension.getMinecraftVersion().get()
                        + "\nentrypoint=" + extension.getEntrypoint().get() + "\nbootstrap=" + extension.getBootstrap().get()
                        + "\ndepends=" + extension.getDependencies().get() + "\n";
                try {
                    var file = generated.get().file("agility.mod.properties").getAsFile().toPath();
                    Files.createDirectories(file.getParent()); Files.writeString(file, text, StandardCharsets.ISO_8859_1);
                } catch (IOException exception) { throw new GradleException("Cannot write Agility descriptor", exception); }
            });
        });
        project.getExtensions().getByType(SourceSetContainer.class).getByName("main").getResources().srcDir(generated);
        project.getTasks().named("processResources").configure(task -> task.dependsOn(descriptor));
        TaskProvider<Jar> jar = project.getTasks().named("jar", Jar.class);
        jar.configure(task -> { task.getArchiveClassifier().set("dev"); task.setPreserveFileTimestamps(false); task.setReproducibleFileOrder(true); });
        var runtimeJar = project.getLayout().getBuildDirectory().file(project.provider(() ->
                "libs/" + project.getName() + "-" + project.getVersion() + ".jar"));
        TaskProvider<Exec> remap = project.getTasks().register("remapAgilityJar", Exec.class, task -> {
            task.setGroup("agility"); task.setDescription("Remap the mod and named target aliases for the official runtime");
            task.dependsOn(jar, prepare);
            task.getInputs().file(jar.flatMap(Jar::getArchiveFile));
            task.getOutputs().file(runtimeJar);
            task.doFirst(ignored -> {
                task.setWorkingDir(home.get().getAsFile());
                task.setCommandLine(extension.getPython().get(), home.get().file("tools/remap_mod.py").getAsFile().toString(),
                        jar.get().getArchiveFile().get().getAsFile().toString(), runtimeJar.get().getAsFile().toString(),
                        "--java-home", extension.getJavaHome().get(), "--minecraft", extension.getMinecraftVersion().get());
                if (server.get()) { task.args("--server"); }
            });
        });
        project.getTasks().named("assemble").configure(task -> task.dependsOn(remap));
        for (boolean debug : new boolean[]{false, true}) {
            project.getTasks().register(debug ? "debugClient" : "runClient", Exec.class, task -> {
                task.setGroup("agility");
                task.setDescription(debug ? "Run a separate Agility client waiting for a local debugger" : "Run the remapped mod in a separate Agility client");
                task.dependsOn(remap);
                task.doFirst(ignored -> {
                    if (server.get()) { throw new GradleException("Server mods run with runServer"); }
                    task.setWorkingDir(home.get().getAsFile());
                    task.setCommandLine(extension.getPython().get(), home.get().file("tools/dev_client.py").getAsFile().toString(),
                            "--state-dir", extension.getRunDirectory().get().getAsFile().toString(),
                            "--mod", runtimeJar.get().getAsFile().toString(), "--minecraft", extension.getMinecraftVersion().get(), "--java",
                            new java.io.File(extension.getJavaHome().get(), "bin/java").getPath());
                    if (debug) {
                        task.args("--debug", "--debug-port", extension.getDebugPort().get().toString(),
                                extension.getDebugSuspend().get() ? "--suspend" : "--no-suspend");
                    }
                });
            });
        }
        for (boolean debug : new boolean[]{false, true}) {
            project.getTasks().register(debug ? "debugServer" : "runServer", Exec.class, task -> {
                task.setGroup("agility");
                task.setDescription(debug ? "Run a local Agility dedicated server waiting for a local debugger"
                        : "Run the remapped mod on a local Agility dedicated server");
                task.dependsOn(remap);
                task.setStandardInput(System.in);
                task.doFirst(ignored -> {
                    if (client.get()) { throw new GradleException("Set agility.environment to server or * to run a server mod"); }
                    task.setWorkingDir(home.get().getAsFile());
                    task.setCommandLine(extension.getPython().get(), home.get().file("tools/dev_server.py").getAsFile().toString(),
                            "--state-dir", extension.getServerDirectory().get().getAsFile().toString(),
                            "--mod", runtimeJar.get().getAsFile().toString(), "--minecraft", extension.getMinecraftVersion().get(), "--java",
                            new java.io.File(extension.getJavaHome().get(), "bin/java").getPath());
                    if (extension.getAcceptEula().get()) { task.args("--accept-eula"); }
                    if (debug) {
                        task.args("--debug", "--debug-port", extension.getDebugPort().get().toString(),
                                extension.getDebugSuspend().get() ? "--suspend" : "--no-suspend");
                    }
                });
            });
        }
    }
}
