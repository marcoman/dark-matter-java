package com.example.darkmatter.ld;

import com.example.darkmatter.model.FeatureFlags;
import com.launchdarkly.sdk.LDContext;
import com.launchdarkly.sdk.LDValue;
import com.launchdarkly.sdk.server.LDClient;
import com.launchdarkly.sdk.server.LDConfig;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Objects;

@Service
public class LaunchDarklyService {

    private final LDClient client;

    public LaunchDarklyService(@Value("${LAUNCHDARKLY_SDK_KEY:}") String sdkKey) {
        if (sdkKey == null || sdkKey.isBlank()) {
            this.client = null;
            return;
        }
        LDConfig config = new LDConfig.Builder().startWait(Duration.ofSeconds(15)).build();
        LDClient c = new LDClient(sdkKey, config);
        if (!c.isInitialized()) {
            try {
                c.close();
            } catch (Exception ignored) {
                /* same as shutdown() */
            }
            this.client = null;
            return;
        }
        this.client = c;
    }

    public boolean isReady() {
        return client != null && client.isInitialized();
    }

    public LDContext userContext(String userName) {
        return LDContext.builder("user-" + userName).name(userName).build();
    }

    public FeatureFlags getFlags(String userName) {
        if (!isReady()) {
            return FeatureFlags.defaults();
        }
        LDContext ctx = userContext(userName);
        try {
            String bg =
                    Objects.requireNonNullElse(
                            client.stringVariation("MAM_BG_COLOR", ctx, "white"), "white");
            return new FeatureFlags(
                    client.boolVariation("MAM_ABOUT", ctx, false),
                    bg.isEmpty() ? "white" : bg,
                    client.boolVariation("MAM_TOGGLE_CASE", ctx, false),
                    client.boolVariation("MAM_DARK_MODE", ctx, false),
                    client.boolVariation("MAM_INLINE_ABOUT", ctx, false));
        } catch (Exception e) {
            return FeatureFlags.defaults();
        }
    }

    public void trackNavClick(String userName, String direction, String fromSlug, String toSlug) {
        if (!isReady()) {
            return;
        }
        LDValue data =
                LDValue.buildObject()
                        .put("from_page", LDValue.of(fromSlug))
                        .put("to_page", LDValue.of(toSlug))
                        .build();
        try {
            client.trackData("nav_click_" + direction, userContext(userName), data);
        } catch (Exception ignored) {
            /* match Node: swallow */
        }
    }

    public void trackNavCaseToggle(
            String userName, String previousCase, String newCase, String fromPage) {
        if (!isReady()) {
            return;
        }
        var ob =
                LDValue.buildObject()
                        .put("previous_case", LDValue.of(previousCase))
                        .put("new_case", LDValue.of(newCase));
        if (fromPage != null) {
            ob.put("from_page", LDValue.of(fromPage));
        } else {
            ob.put("from_page", LDValue.ofNull());
        }
        LDValue data = ob.build();
        try {
            client.trackData("nav_case_toggle_clicked", userContext(userName), data);
        } catch (Exception ignored) {
            /* swallow */
        }
    }

    public void trackUiColorMode(String userName, String mode) {
        if (!isReady() || (!"light".equals(mode) && !"dark".equals(mode))) {
            return;
        }
        LDValue data = LDValue.buildObject().put("mode", LDValue.of(mode)).build();
        try {
            client.trackData("ui_color_mode", userContext(userName), data);
        } catch (Exception ignored) {
            /* swallow */
        }
    }

    public void trackInlineAbout(String userName, double loadMs, boolean mamInlineAbout) {
        if (!isReady()) {
            return;
        }
        LDValue data =
                LDValue.buildObject()
                        .put("mam_inline_about", LDValue.of(mamInlineAbout))
                        .put("load_ms", LDValue.of(Math.round(loadMs * 100.0) / 100.0))
                        .build();
        try {
            System.out.printf(
                    "Tracking inline_about for %s with load_ms: %s and mam_inline_about: %s%n",
                    userName, loadMs, mamInlineAbout);
            client.trackMetric("inline_about", userContext(userName), data, loadMs);
        } catch (Exception ignored) {
            /* swallow */
        }
    }

    @PreDestroy
    public void shutdown() {
        if (client != null) {
            try {
                client.close();
            } catch (Exception ignored) {
                /* swallow */
            }
        }
    }
}
