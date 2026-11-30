package dev.eviemod.paintbrush;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HypixelPacketPolicyTest {
    @Test void reloadOnlySelectedPacksStillUsingTheOldResources() {
        Object oldPack = new Object(), reloadedPack = new Object();
        assertTrue(TexturePackBypasser.needsReload(true, oldPack, oldPack));
        assertTrue(TexturePackBypasser.needsReload(true, null, oldPack));
        assertTrue(TexturePackBypasser.needsReload(true, null, null));
        assertFalse(TexturePackBypasser.needsReload(false, oldPack, oldPack));
        assertFalse(TexturePackBypasser.needsReload(true, reloadedPack, oldPack));
        assertFalse(TexturePackBypasser.needsReload(true, reloadedPack, null));
    }

    private static final String PACK_URL = "https://resourcepacks.hypixel.net/SkyBlock/deployment/84.zip";

    @Test void bypassDoesNotDependOnALocalPackOrDeployment() {
        // No installed pack or advertised hash is needed, including before the first update check.
        assertTrue(TexturePackBypasser.shouldBypass(true, "mc.hypixel.net:25565", PACK_URL));
        assertTrue(TexturePackBypasser.shouldBypass(true, "HYPIXEL.NET", PACK_URL));
        assertTrue(TexturePackBypasser.shouldBypass(true, "alpha.hypixel.net",
            "https://resourcepacks.hypixel.net/SkyBlock/new-deployment/85.zip"));
        assertTrue(TexturePackBypasser.shouldBypass(true, "hypixel.net", PACK_URL + "?revision=new"));
    }

    @Test void disabledBypassKeepsVanillaHandling() {
        assertFalse(TexturePackBypasser.shouldBypass(false, "hypixel.net", PACK_URL));
    }

    @Test void otherServersKeepVanillaHandling() {
        for (String host : new String[]{"hypixel.net.evil.example", "fakehypixel.net", "localhost", "127.0.0.1", ""})
            assertFalse(TexturePackBypasser.shouldBypass(true, host, PACK_URL), host);
        assertFalse(TexturePackBypasser.shouldBypass(true, null, PACK_URL));
    }

    @Test void unknownOrMalformedPackUrlsKeepVanillaHandling() {
        for (String url : new String[]{null, "", "not a URL", "https://[invalid",
                "https:resourcepacks.hypixel.net/SkyBlock/pack.zip",
                "http://resourcepacks.hypixel.net/SkyBlock/pack.zip",
                "https://resourcepacks.hypixel.net.evil.example/SkyBlock/pack.zip",
                "https://example.com/SkyBlock/pack.zip",
                "https://resourcepacks.hypixel.net@evil.example/SkyBlock/pack.zip",
                "https://user@resourcepacks.hypixel.net/SkyBlock/pack.zip",
                "https://resourcepacks.hypixel.net:1234/SkyBlock/pack.zip",
                "https://resourcepacks.hypixel.net/OtherGame/pack.zip",
                "https://resourcepacks.hypixel.net/SkyBlockish/pack.zip",
                "https://resourcepacks.hypixel.net", PACK_URL + "#fragment"})
            assertFalse(TexturePackBypasser.shouldBypass(true, "hypixel.net", url), url);
    }
}
