package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class AlphaResourcesTest {
    @Test
    void survivalRecipesAndNamesExist() throws IOException {
        Path root = resources();
        List<String> recipes = List.of(
                "silicon_dust.json",
                "technical_silicon.json",
                "semi_refined_silicon.json",
                "refined_silicon.json",
                "trimmed_silicon_ingot.json",
                "raw_silicon_wafer.json",
                "polished_silicon_wafer.json",
                "polished_silicon_wafer_washing.json",
                "chip_base.json",
                "chip_lid.json",
                "package_pin.json",
                "expose_wafer.json",
                "package_die.json",
                "package_pin_attach.json",
                "package_lid.json",
                "ic_drafting_table.json",
                "chip_blueprint.json"
        );
        for (String recipe : recipes) {
            assertTrue(Files.isRegularFile(root.resolve("data/computerworks/recipe").resolve(recipe)), recipe);
        }
        String wafers = Files.readString(root.resolve("data/computerworks/recipe/raw_silicon_wafer.json"));
        assertTrue(wafers.contains("\"count\": 64"));
        assertTrue(Files.notExists(root.resolve("data/computerworks/recipe/breadboard.json")));
        assertTrue(Files.isRegularFile(root.resolve("disabled/breadboard.json")));
        String tabs = Files.readString(root.getParent().resolve("java/com/computerworks/registry/ModCreativeTabs.java"));
        assertTrue(tabs.contains("ComputerWorksFeatures.BREADBOARDS"));
        String table = Files.readString(root.resolve("data/computerworks/recipe/ic_drafting_table.json"));
        assertTrue(table.contains("create:brass_sheet"));
        assertTrue(table.contains("create:electron_tube"));
        String pins = Files.readString(root.resolve("data/computerworks/tags/item/package_pins.json"));
        assertTrue(pins.contains("powergrid:iron_wire"));
        assertTrue(pins.contains("computerworks:package_pin"));

        String en = Files.readString(root.resolve("assets/computerworks/lang/en_us.json"));
        String ru = Files.readString(root.resolve("assets/computerworks/lang/ru_ru.json"));
        for (String key : List.of(
                "item.computerworks.silicon_dust",
                "item.computerworks.polished_silicon_wafer",
                "tooltip.computerworks.wafer.area",
                "tooltip.computerworks.dip_chip.burnt",
                "screen.computerworks.help.production",
                "goggle.computerworks.dip.burnt"
        )) {
            assertTrue(en.contains("\"" + key + "\""), key);
            assertTrue(ru.contains("\"" + key + "\""), key);
        }
        assertTrue(Files.isRegularFile(root.resolve("assets/computerworks/textures/item/bare_die.png")));
        Path properties = root.getParent().getParent().getParent().resolve("gradle.properties");
        if (!Files.isRegularFile(properties)) {
            properties = Path.of("gradle.properties");
        }
        assertEquals("0.2.0-alpha-dev10", Files.readAllLines(properties).stream()
                .filter(line -> line.startsWith("mod_version="))
                .findFirst()
                .orElse("")
                .substring("mod_version=".length()));
    }

    private static Path resources() {
        Path direct = Path.of("src/main/resources");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path cursor = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6 && cursor != null; i++) {
            Path candidate = cursor.resolve("src/main/resources");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            cursor = cursor.getParent();
        }
        return direct;
    }
}
