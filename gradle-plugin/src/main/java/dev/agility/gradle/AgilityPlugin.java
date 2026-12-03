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

/** Local-development plugin. includeBuild the plugin directory; no publication is required. */
public final class AgilityPlugin implements Plugin<Project> {
    @Override public void apply(Project project) {
        project.getPluginManager().apply("java-library");
        AgilityExtension extension = project.getExtensions().create("agility", AgilityExtension.class);
        extension.getJavaHome().convention(System.getProperty("java.home"));
        extension.getPython().convention("python3");
        Provider<Directory> home = extension.getHomeDirectory();
        extension.getMinecraftVersion().convention(home.map(directory -> {
            Properties metadata = new Properties();
            try (var input = Files.newInputStream(directory.file("gradle.properties").getAsFile().toPath())) {
                metadata.load(input);
            } catch (IOException exception) { throw new GradleException("Cannot read Agility Minecraft target", exception); }
            return metadata.getProperty("minecraftVersion");
        }));
        extension.getModId().convention(project.getName().replace('-', '_'));
        extension.getEntrypoint().convention("");
        extension.getBootstrap().convention("");
        extension.getDependencies().convention("");
        extension.getRunDirectory().convention(project.getLayout().getProjectDirectory().dir("run"));
        extension.getDebugPort().convention(5005);
        extension.getDebugSuspend().convention(true);
        project.getExtensions().getByType(JavaPluginExtension.class).getToolchain().getLanguageVersion()
                .convention(extension.getMinecraftVersion().map(version -> JavaLanguageVersion.of(version.startsWith("26.") ? 25 : 21)));
        Provider<String> loaderVersion = home.map(directory -> {
            Properties metadata = new Properties();
            try (var input = Files.newInputStream(directory.file("gradle.properties").getAsFile().toPath())) {
                metadata.load(input);
            } catch (IOException exception) { throw new GradleException("Cannot read Agility SDK version", exception); }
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
            task.getInputs().property("minecraft", extension.getMinecraftVersion());
            task.getInputs().files(home.map(dir -> dir.dir("api/src/main")), home.map(dir -> dir.dir("tools")));
            task.getOutputs().files(home.map(dir -> dir.file("api/build/libs/agility-api-" + loaderVersion.get() + ".jar")),
                    home.map(dir -> dir.file("build/minecraft/named-" + extension.getMinecraftVersion().get() + ".jar")), home.map(dir -> dir.dir("build/game-tools")));
            task.doFirst(ignored -> {
                if (!extension.getMinecraftVersion().get().equals("1.21.11")) {
                    throw new GradleException("Only Minecraft 1.21.11 has a tested Agility development workspace");
                }
                task.setWorkingDir(home.get().getAsFile());
                task.environment("AGILITY_MINECRAFT_VERSION", extension.getMinecraftVersion().get());
                task.setCommandLine(extension.getPython().get(), home.get().file("tools/remap_mod.py").getAsFile().toString(),
                        "--prepare", "--java-home", extension.getJavaHome().get());
            });
        });
        project.getDependencies().add("compileOnly", project.files(home.map(dir -> dir.file("api/build/libs/agility-api-" + loaderVersion.get() + ".jar"))));
        project.getDependencies().add("compileOnly", project.files(home.map(dir -> dir.file("build/minecraft/named-" + extension.getMinecraftVersion().get() + ".jar"))));
        project.getDependencies().add("compileOnly", project.files(home.map(dir ->
                project.fileTree(dir.dir(".deps/game/cache/compile-libraries/" + extension.getMinecraftVersion().get()).getAsFile(), tree -> tree.include("**/*.jar")))));
        project.getTasks().named("compileJava").configure(task -> task.dependsOn(prepare));
        Provider<Directory> generated = project.getLayout().getBuildDirectory().dir("generated/agility");
        TaskProvider<Task> descriptor = project.getTasks().register("generateAgilityDescriptor", task -> {
            task.setGroup("agility");
            task.getInputs().property("id", extension.getModId());
            task.getInputs().property("entrypoint", extension.getEntrypoint());
            task.getInputs().property("bootstrap", extension.getBootstrap());
            task.getInputs().property("minecraft", extension.getMinecraftVersion());
            task.getInputs().property("depends", extension.getDependencies());
            task.getInputs().property("version", project.provider(() -> project.getVersion().toString()));
            task.getOutputs().file(generated.map(dir -> dir.file("agility.mod.properties")));
            task.doLast(ignored -> {
                if (!extension.getModId().get().matches("[a-z][a-z0-9_-]{1,63}") || extension.getEntrypoint().get().isBlank()) {
                    throw new GradleException("Set agility.modId and agility.entrypoint to valid native mod values");
                }
                String text = "id=" + extension.getModId().get() + "\nversion=" + project.getVersion()
                        + "\napi=1\nnamespace=named\nenvironment=client\nminecraft=" + extension.getMinecraftVersion().get()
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
                task.environment("AGILITY_MINECRAFT_VERSION", extension.getMinecraftVersion().get());
                task.setCommandLine(extension.getPython().get(), home.get().file("tools/remap_mod.py").getAsFile().toString(),
                        jar.get().getArchiveFile().get().getAsFile().toString(), runtimeJar.get().getAsFile().toString(),
                        "--java-home", extension.getJavaHome().get());
            });
        });
        project.getTasks().named("assemble").configure(task -> task.dependsOn(remap));
        for (boolean debug : new boolean[]{false, true}) {
            project.getTasks().register(debug ? "debugClient" : "runClient", Exec.class, task -> {
                task.setGroup("agility");
                task.setDescription(debug ? "Run a separate Agility client waiting for a local debugger" : "Run the remapped mod in a separate Agility client");
                task.dependsOn(remap);
                task.doFirst(ignored -> {
                    task.setWorkingDir(home.get().getAsFile());
                task.environment("AGILITY_MINECRAFT_VERSION", extension.getMinecraftVersion().get());
                    task.setCommandLine(extension.getPython().get(), home.get().file("tools/dev_client.py").getAsFile().toString(),
                            "--state-dir", extension.getRunDirectory().get().getAsFile().toString(),
                            "--mod", runtimeJar.get().getAsFile().toString(), "--java",
                            new java.io.File(extension.getJavaHome().get(), "bin/java").getPath());
                    if (debug) {
                        task.args("--debug", "--debug-port", extension.getDebugPort().get().toString(),
                                extension.getDebugSuspend().get() ? "--suspend" : "--no-suspend");
                    }
                });
            });
        }
    }
}
