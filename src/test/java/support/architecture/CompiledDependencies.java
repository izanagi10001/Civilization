package support.architecture;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;

public final class CompiledDependencies {
    private static final Pattern DEPENDENCY = Pattern.compile("^\\s+(\\S+)\\s+->\\s+(\\S+)\\s+(.+)$");

    private CompiledDependencies() {
    }

    public static Path sourceRoot() {
        Path root = Path.of(System.getProperty("architecture.sourceRoot", "src/main/java"))
                .toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            throw new IllegalStateException("Main sources not found: " + root);
        }
        return root;
    }

    public static List<Path> sourceFiles() throws IOException {
        try (var files = Files.walk(sourceRoot())) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> !Set.of("module-info.java", "package-info.java")
                            .contains(file.getFileName().toString()))
                    .sorted().toList();
        }
    }

    public static Set<String> mainClasses() throws IOException {
        Path root = sourceRoot();
        return sourceFiles().stream()
                .map(root::relativize)
                .map(Path::toString)
                .map(name -> name.substring(0, name.length() - ".java".length()))
                .map(name -> name.replace('\\', '.').replace('/', '.'))
                .collect(Collectors.toUnmodifiableSet());
    }

    public static List<ClassDependency> scan(Path classes) throws IOException {
        Set<String> mainClasses = mainClasses();
        if (mainClasses.isEmpty()) throw new IllegalStateException("No main classes to verify");
        for (String name : mainClasses) {
            Path compiledClass = classes.resolve(name.replace('.', '/') + ".class");
            if (!Files.isRegularFile(compiledClass)) {
                throw new IllegalStateException("Compile main sources before verification: " + compiledClass);
            }
        }
        ToolProvider jdeps = ToolProvider.findFirst("jdeps")
                .orElseThrow(() -> new IllegalStateException("Architecture tests require a full JDK with jdeps"));
        StringWriter output = new StringWriter();
        StringWriter errors = new StringWriter();
        int result = jdeps.run(new PrintWriter(output), new PrintWriter(errors),
                "-verbose:class", "-filter:none", "--ignore-missing-deps", "--multi-release", "17",
                "--class-path", System.getProperty("java.class.path"), classes.toString());
        if (result != 0) throw new IllegalStateException("jdeps failed: " + errors + output);
        List<ClassDependency> dependencies = output.toString().lines()
                .map(DEPENDENCY::matcher)
                .filter(matcher -> matcher.matches())
                .map(matcher -> new ClassDependency(matcher.group(1), matcher.group(2), matcher.group(3).trim()))
                .filter(dependency -> mainClasses.contains(topLevelClass(dependency.source())))
                .distinct().toList();
        Set<String> analyzedClasses = dependencies.stream()
                .map(dependency -> topLevelClass(dependency.source())).collect(Collectors.toSet());
        if (!analyzedClasses.containsAll(mainClasses)) {
            throw new IllegalStateException("Incomplete dependency analysis: " + mainClasses.stream()
                    .filter(name -> !analyzedClasses.contains(name)).sorted().toList());
        }
        return dependencies;
    }

    private static String topLevelClass(String name) {
        int nestedClass = name.indexOf('$');
        return nestedClass < 0 ? name : name.substring(0, nestedClass);
    }
}
