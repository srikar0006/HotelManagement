package com.hotel.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Architecture test: reads every source file and fails if a package depends on something it must
 * not. This turns the Dependency Inversion rule from a promise into something the build checks.
 */
class DependencyRulesTest {

    private static final Path SOURCES = Path.of("src/main/java/com/hotel");

    /** One source file with its package folder (e.g. "booking") and its import lines. */
    private record SourceFile(Path path, String topPackage, List<String> imports) {
    }

    private List<SourceFile> allSourceFiles() throws IOException {
        List<SourceFile> files = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(SOURCES)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                String topPackage = SOURCES.relativize(path).getName(0).toString();
                List<String> imports = Files.readAllLines(path).stream()
                        .map(String::trim)
                        .filter(line -> line.startsWith("import "))
                        .toList();
                files.add(new SourceFile(path, topPackage, imports));
            }
        }
        return files;
    }

    private List<String> violations(List<String> allowedPackages, String forbiddenImport) throws IOException {
        List<String> found = new ArrayList<>();
        for (SourceFile file : allSourceFiles()) {
            if (allowedPackages.contains(file.topPackage())) {
                continue;
            }
            for (String line : file.imports()) {
                if (line.startsWith("import " + forbiddenImport) || line.startsWith("import static " + forbiddenImport)) {
                    found.add(file.path() + " -> " + line);
                }
            }
        }
        return found;
    }

    @Test
    void sourceFolderExists() {
        assertTrue(Files.isDirectory(SOURCES), "run the tests from the project root");
    }

    @Test
    void onlyInfrastructureAndAppUseInfrastructure() throws IOException {
        List<String> found = violations(List.of("infrastructure", "app"), "com.hotel.infrastructure");
        assertTrue(found.isEmpty(), "Domain code must depend on ports, not adapters:\n" + String.join("\n", found));
    }

    @Test
    void onlyApiAndAppUseSpring() throws IOException {
        List<String> found = violations(List.of("api", "app"), "org.springframework");
        assertTrue(found.isEmpty(), "Domain code must stay framework-free:\n" + String.join("\n", found));
    }

    @Test
    void nobodyDependsOnTheApiLayer() throws IOException {
        List<String> found = violations(List.of("api", "app"), "com.hotel.api");
        assertTrue(found.isEmpty(), "The API is the outermost layer:\n" + String.join("\n", found));
    }

    @Test
    void domainDoesNotDependOnTheCompositionRoot() throws IOException {
        List<String> found = violations(List.of("app"), "com.hotel.app");
        assertTrue(found.isEmpty(), "Only the composition root knows the composition root:\n" + String.join("\n", found));
    }
}
