package com.mikael.offlineai;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProviderCatalogTest {
    @Test
    public void hasSeveralProvidersAndCustomEndpoint() {
        assertTrue(ProviderCatalog.all().size() >= 8);
        assertTrue(ProviderCatalog.byId("custom").baseUrl.isEmpty());
    }

    @Test
    public void providerIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (ProviderCatalog.Provider provider : ProviderCatalog.all()) {
            assertTrue("ID duplicado: " + provider.id, ids.add(provider.id));
        }
    }

    @Test
    public void presetEndpointsUseHttps() {
        for (ProviderCatalog.Provider provider : ProviderCatalog.all()) {
            if (!"custom".equals(provider.id)) {
                assertTrue(provider.baseUrl.startsWith("https://"));
            }
        }
    }

    @Test
    public void customProviderIsPresent() {
        boolean found = false;
        for (ProviderCatalog.Provider provider : ProviderCatalog.all()) {
            if ("custom".equals(provider.id)) found = true;
        }
        assertFalse(ProviderCatalog.all().isEmpty());
        assertTrue(found);
    }
}
