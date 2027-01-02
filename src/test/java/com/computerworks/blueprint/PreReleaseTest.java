package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

import com.computerworks.component.ChipBlueprintComponent;

class PreReleaseTest {
    @Test
    void blankLayoutsAreNotDesigns() {
        assertFalse(ChipLayout.empty().hasDesign());
        assertFalse(ChipLayout.empty(8).hasDesign());
        ChipLayout namedOnly = ChipLayout.empty(16);
        namedOnly.setPackagePins(8);
        assertFalse(namedOnly.hasDesign());
    }

    @Test
    void aPinOrADrawnCellIsADesign() {
        ChipLayout pinned = ChipLayout.empty(8);
        pinned.setPin(new Pin(0, 2, 1, "IN", PinType.INPUT));
        assertTrue(pinned.hasDesign());

        ChipLayout drawn = ChipLayout.empty(8);
        drawn.setDiffusion(2, 2, Diffusion.N);
        assertTrue(drawn.hasDesign());
    }

    @Test
    void onlyAnUncompiledDesignGetsTheWarningMark() {
        assertFalse(BlueprintMarks.uncompiledDesign(null, false));
        assertFalse(BlueprintMarks.uncompiledDesign(ChipBlueprintComponent.empty(), false));
        ChipLayout layout = ChipLayout.empty(8);
        layout.setPin(new Pin(0, 2, 1, "IN", PinType.INPUT));
        ChipBlueprintComponent designed = new ChipBlueprintComponent("inv", layout);
        assertTrue(BlueprintMarks.uncompiledDesign(designed, false));
        assertFalse(BlueprintMarks.uncompiledDesign(designed, true));
    }

    @Test
    void compileButtonSitsBesideDipAndEditsClearTheStamp() throws IOException {
        Path root = project();
        String menu = Files.readString(root.resolve("src/main/java/com/computerworks/menu/IcDraftingTableMenu.java"));
        assertTrue(menu.contains("COMPILE_X = 246 + 42"));
        assertTrue(menu.contains("COMPILE_Y = 196"));
        assertTrue(menu.contains("COMPILE_WIDTH = 94"));
        assertTrue(menu.contains("updated.remove(ModDataComponents.COMPILED_CHIP.get())"));
        String screen = Files.readString(root.resolve("src/main/java/com/computerworks/client/IcDraftingTableScreen.java"));
        assertTrue(screen.contains("IcDraftingTableMenu.COMPILE_X"));
        assertTrue(screen.contains("compileInTable()"));
        String processing = Files.readString(root.resolve("src/main/java/com/computerworks/silicon/SiliconProcessing.java"));
        assertTrue(processing.contains("if (stored == null || data == null)"));
    }

    @Test
    void logoCreditsAndCompileTextAreInPlace() throws Exception {
        Path root = project();
        Path logo = root.resolve("src/main/resources/computerworks-logo.png");
        assertTrue(Files.isRegularFile(logo));
        byte[] bytes = Files.readAllBytes(logo);
        assertEquals(400, ((bytes[16] & 0xFF) << 24) | ((bytes[17] & 0xFF) << 16) | ((bytes[18] & 0xFF) << 8) | (bytes[19] & 0xFF));
        assertEquals(400, ((bytes[20] & 0xFF) << 24) | ((bytes[21] & 0xFF) << 16) | ((bytes[22] & 0xFF) << 8) | (bytes[23] & 0xFF));
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        assertEquals("057549a91f44a97edecaf444a7af4384339f38c837f67203ef1a0e82728ef735", hash);

        String toml = Files.readString(root.resolve("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(toml.contains("logoFile=\"computerworks-logo.png\""));
        assertTrue(toml.contains("credits=\"Toko: idea, design, logo, testing, textures. Modovich (AI assistant): code.\""));
        assertTrue(toml.contains("issueTrackerURL=\"https://github.com/TORDered-rgb/create-computer-works/issues\""));
        assertFalse(toml.toLowerCase().contains("temporary"));
        String properties = Files.readString(root.resolve("gradle.properties"));
        assertTrue(properties.contains("mod_authors=Toko, Modovich"));
        assertTrue(properties.contains("mod_version=0.2.0-alpha-dev11"));

        String license = Files.readString(root.resolve("LICENSE"));
        assertTrue(license.contains("Copyright (c) 2026 Toko"));
        assertTrue(Files.isRegularFile(root.resolve("TEMPLATE_LICENSE.txt")));
        assertFalse(Files.isRegularFile(root.resolve("AGENTS.md")));

        String readme = Files.readString(root.resolve("README.md"));
        String readmeRu = Files.readString(root.resolve("README.ru.md"));
        assertTrue(readme.contains("Toko: idea, design, logo, testing, textures. Modovich (AI assistant): code."));
        assertTrue(readme.contains("README.ru.md"));
        assertTrue(readme.contains("src/main/resources/computerworks-logo.png"));
        assertTrue(readme.contains("https://github.com/TORDered-rgb/create-computer-works/issues"));
        assertFalse(readme.toLowerCase().contains("temporary"));
        assertFalse(readme.toLowerCase().contains("modrinth"));
        assertTrue(readme.contains("Compile"));
        assertTrue(readmeRu.contains("README.md"));
        assertTrue(readmeRu.contains("Скомпилировать"));
        assertTrue(readmeRu.contains("Toko"));

        String en = Files.readString(root.resolve("src/main/resources/assets/computerworks/lang/en_us.json"));
        String ru = Files.readString(root.resolve("src/main/resources/assets/computerworks/lang/ru_ru.json"));
        assertTrue(en.contains("\"screen.computerworks.compile\": \"Compile\""));
        assertTrue(ru.contains("\"screen.computerworks.compile\": \"Скомпилировать\""));
        assertTrue(en.contains("Not compiled."));
        assertTrue(ru.contains("Не скомпилирован."));
        assertFalse(en.contains("compile the blueprint with Shift+right-click"));
        assertFalse(ru.contains("Полировка, Shift+ПКМ по чертежу"));
    }

    private static Path project() {
        Path cursor = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6 && cursor != null; i++) {
            if (Files.isRegularFile(cursor.resolve("gradle.properties"))) {
                return cursor;
            }
            cursor = cursor.getParent();
        }
        return Path.of("").toAbsolutePath();
    }
}
