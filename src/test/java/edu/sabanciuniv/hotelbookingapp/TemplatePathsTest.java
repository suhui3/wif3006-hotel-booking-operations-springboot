package edu.sabanciuniv.hotelbookingapp;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * A template path that starts with a slash works from the IDE, but is not found in the packaged jar.
 */
class TemplatePathsTest {

    @Test
    void noTemplatePathStartsWithASlash() throws IOException {
        List<Path> templates;
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/templates"))) {
            templates = files.filter(file -> file.toString().endsWith(".html")).toList();
        }
        assertFalse(templates.isEmpty());

        assertEquals(List.of(), templates.stream().filter(this::hasLeadingSlash).toList());
    }

    private boolean hasLeadingSlash(Path template) {
        try {
            return Files.readString(template).contains("~{/");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

}
