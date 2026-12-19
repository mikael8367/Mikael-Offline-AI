package com.mikael.offlineai;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ModelFileValidatorTest {
    @Test
    public void acceptsGgufExtension() {
        assertTrue(ModelFileValidator.hasGgufExtension("modelo.gguf"));
    }

    @Test
    public void acceptsUppercaseAndMixedCaseExtension() {
        assertTrue(ModelFileValidator.hasGgufExtension("MODELO.GGUF"));
        assertTrue(ModelFileValidator.hasGgufExtension("Modelo.GgUf"));
    }

    @Test
    public void rejectsUnsupportedExtensions() {
        assertFalse(ModelFileValidator.hasGgufExtension("modelo.bin"));
        assertFalse(ModelFileValidator.hasGgufExtension("modelo.gguf.txt"));
    }

    @Test
    public void rejectsNullAndBlankNames() {
        assertFalse(ModelFileValidator.hasGgufExtension(null));
        assertFalse(ModelFileValidator.hasGgufExtension(""));
        assertFalse(ModelFileValidator.hasGgufExtension("   "));
    }
}
