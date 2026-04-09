package com.example.darkmatter.web;

import com.example.darkmatter.ld.LaunchDarklyService;
import com.example.darkmatter.model.FeatureFlags;
import com.example.darkmatter.support.SysInfoFactory;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
public class PageController {

    private static final String AUTHOR = "Marco";
    private static final List<String> LIBRARIES =
            List.of("spring-boot-starter-web", "spring-boot-starter-thymeleaf", "launchdarkly-java-server-sdk");

    private record NavEdge(String redirect, String toSlug) {}

    private static final Map<String, Map<String, NavEdge>> NAV =
            Map.of(
                    "upper-left",
                    Map.of(
                            "right", new NavEdge("/upper-right", "upper-right"),
                            "down", new NavEdge("/lower-left", "lower-left")),
                    "upper-right",
                    Map.of(
                            "left", new NavEdge("/upper-left", "upper-left"),
                            "down", new NavEdge("/lower-right", "lower-right")),
                    "lower-left",
                    Map.of(
                            "right", new NavEdge("/lower-right", "lower-right"),
                            "up", new NavEdge("/upper-left", "upper-left")),
                    "lower-right",
                    Map.of(
                            "up", new NavEdge("/upper-right", "upper-right"),
                            "left", new NavEdge("/lower-left", "lower-left")));

    private static final Set<String> VALID_DIRECTIONS = Set.of("up", "down", "left", "right");

    private final LaunchDarklyService ld;

    public PageController(LaunchDarklyService ld) {
        this.ld = ld;
    }

    /** Browsers request this on every page load; without a mapping it returns 404 and clutters logs. */
    @GetMapping(value = "/favicon.ico", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @ResponseBody
    public ResponseEntity<Void> favicon() {
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/")
    public String homeGet(HttpSession session) {
        if (session.getAttribute("name") != null) {
            return "redirect:/upper-left";
        }
        return "login";
    }

    @PostMapping("/")
    public String homePost(@RequestParam("name") String name, HttpSession session, Model model) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            model.addAttribute("error", "Please enter your name.");
            return "login";
        }
        session.setAttribute("name", n);
        session.setAttribute("fromPage", null);
        session.setAttribute("navCase", "lower");
        session.removeAttribute("ldUiColorModeMetricSent");
        return "redirect:/upper-left";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    @PostMapping("/toggle-nav-case")
    public String toggleNavCase(
            @RequestParam(value = "next_page", required = false) String nextPage, HttpSession session) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return "redirect:/";
        }
        FeatureFlags flags = ld.getFlags(userName);
        if (flags.mamToggleCase()) {
            String current = (String) session.getAttribute("navCase");
            if (current == null) {
                current = "lower";
            }
            String newCase = "lower".equals(current) ? "upper" : "lower";
            ld.trackNavCaseToggle(
                    userName, current, newCase, (String) session.getAttribute("fromPage"));
            session.setAttribute("navCase", newCase);
        }
        if (nextPage != null && nextPage.startsWith("/")) {
            return "redirect:" + nextPage;
        }
        return "redirect:/upper-left";
    }

    @PostMapping("/api/ui-color-mode")
    public ResponseEntity<Map<String, Object>> uiColorMode(
            @RequestBody Map<String, Object> body, HttpSession session) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        FeatureFlags flags = ld.getFlags(userName);
        if (!flags.mamDarkMode()) {
            return ResponseEntity.ok(Map.of("ok", true, "ignored", true));
        }
        Object m = body.get("mode");
        String mode = m == null ? "" : String.valueOf(m).toLowerCase();
        if (!"light".equals(mode) && !"dark".equals(mode)) {
            return ResponseEntity.badRequest().body(Map.of("error", "mode must be light or dark"));
        }
        ld.trackUiColorMode(userName, mode);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/api/inline-about-load")
    public ResponseEntity<Map<String, Object>> inlineAboutLoad(
            @RequestBody Map<String, Object> body, HttpSession session) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        FeatureFlags flags = ld.getFlags(userName);
        Object raw = body.get("load_ms");
        System.out.println("load_ms: " + raw);
        double loadMs;
        try {
            loadMs = Double.parseDouble(String.valueOf(raw));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "invalid load_ms"));
        }
        if (loadMs < 0 || loadMs > 600000 || Double.isNaN(loadMs)) {
            return ResponseEntity.badRequest().body(Map.of("error", "load_ms out of range"));
        }
        ld.trackInlineAbout(userName, loadMs, flags.mamInlineAbout());
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @GetMapping("/nav/go/{direction}")
    public String navGo(@PathVariable String direction, HttpSession session) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return "redirect:/";
        }
        String d = direction == null ? "" : direction.toLowerCase();
        if (!VALID_DIRECTIONS.contains(d)) {
            return "redirect:/upper-left";
        }
        String current = (String) session.getAttribute("fromPage");
        if (current == null || !NAV.containsKey(current)) {
            current = "upper-left";
        }
        Map<String, NavEdge> edges = NAV.get(current);
        if (edges == null || !edges.containsKey(d)) {
            return "redirect:/upper-left";
        }
        NavEdge edge = edges.get(d);
        ld.trackNavClick(userName, d, current, edge.toSlug());
        return "redirect:" + edge.redirect();
    }

    @GetMapping("/upper-left")
    public String upperLeft(HttpSession session, Model model) {
        return renderCorner(session, model, "upper-left", "Upper Left", false, true, false, true);
    }

    @GetMapping("/upper-right")
    public String upperRight(HttpSession session, Model model) {
        return renderCorner(session, model, "upper-right", "Upper Right", false, true, true, false);
    }

    @GetMapping("/lower-left")
    public String lowerLeft(HttpSession session, Model model) {
        return renderCorner(session, model, "lower-left", "Lower Left", true, false, false, true);
    }

    @GetMapping("/lower-right")
    public String lowerRight(HttpSession session, Model model) {
        return renderCorner(session, model, "lower-right", "Lower Right", true, false, true, false);
    }

    @GetMapping("/about")
    public String about(HttpSession session, Model model) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return "redirect:/";
        }
        FeatureFlags flags = ld.getFlags(userName);
        if (!flags.mamAbout()) {
            return "redirect:/upper-left";
        }
        reportUiColorModeWhenFlagOff(session, userName, flags);
        addBannerModel(model, session, flags, false);
        model.addAttribute("title", "About - Dark Matter");
        model.addAttribute("currentPath", "/about");
        addAboutModel(model);
        model.addAttribute("showInlineAbout", false);
        return "about";
    }

    private String renderCorner(
            HttpSession session,
            Model model,
            String pageSlug,
            String cornerTitle,
            boolean navUp,
            boolean navDown,
            boolean navLeft,
            boolean navRight) {
        String userName = (String) session.getAttribute("name");
        if (userName == null) {
            return "redirect:/";
        }
        String fromPage = (String) session.getAttribute("fromPage");
        session.setAttribute("fromPage", pageSlug);
        FeatureFlags flags = ld.getFlags(userName);
        reportUiColorModeWhenFlagOff(session, userName, flags);
        model.addAttribute("title", cornerTitle + " - Dark Matter");
        model.addAttribute("cornerTitle", cornerTitle);
        model.addAttribute("fromPage", fromPage);
        model.addAttribute("navUp", navUp);
        model.addAttribute("navDown", navDown);
        model.addAttribute("navLeft", navLeft);
        model.addAttribute("navRight", navRight);
        model.addAttribute("currentPath", "/" + pageSlug);
        addBannerModel(model, session, flags, true);
        if (flags.mamInlineAbout()) {
            model.addAttribute("showInlineAbout", true);
            addAboutModel(model);
        } else {
            model.addAttribute("showInlineAbout", false);
        }
        return "nav-corner";
    }

    private void addBannerModel(Model model, HttpSession session, FeatureFlags flags, boolean recordInline) {
        model.addAttribute("name", session.getAttribute("name"));
        model.addAttribute("showAbout", flags.mamAbout());
        model.addAttribute("bgColor", flags.mamBgColor());
        model.addAttribute("showToggleCase", flags.mamToggleCase());
        model.addAttribute("showDarkModeToggle", flags.mamDarkMode());
        String nc = (String) session.getAttribute("navCase");
        model.addAttribute("navCaseUpper", "upper".equals(nc));
        model.addAttribute("recordInlineLoadMetric", recordInline);
    }

    private void addAboutModel(Model model) {
        model.addAttribute("sysInfo", SysInfoFactory.create());
        model.addAttribute("libraries", LIBRARIES);
        model.addAttribute("author", AUTHOR);
    }

    private void reportUiColorModeWhenFlagOff(HttpSession session, String userName, FeatureFlags flags) {
        if (flags.mamDarkMode()) {
            return;
        }
        Boolean sent = (Boolean) session.getAttribute("ldUiColorModeMetricSent");
        if (Boolean.TRUE.equals(sent)) {
            return;
        }
        ld.trackUiColorMode(userName, "light");
        session.setAttribute("ldUiColorModeMetricSent", true);
    }
}
