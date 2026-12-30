package com.briefready.ai;

import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechnologyExplanation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Generates an independent, beginner-friendly, jargon-free {@link TechnologyExplanation}
 * for every discrete technology included in {@link CategoryRecommendation} items.
 */
public final class DeterministicTechnologyExplanationSupport {

    private DeterministicTechnologyExplanationSupport() {
    }

    public static List<TechnologyExplanation> explainAll(
            BriefAnalysisResponse brief,
            DeveloperPreferences prefs,
            List<CategoryRecommendation> recommendations
    ) {
        if (recommendations == null || recommendations.isEmpty()) {
            return List.of();
        }

        String projectLabel = resolveProjectLabel(brief);
        String projectUseSummary = resolveProjectUseContext(brief);
        String timelineSummary = prefs != null && prefs.developmentTimeline() != null
                ? prefs.developmentTimeline().durationDays() + "-day timeline"
                : "target schedule";
        String budgetSummary = prefs != null && prefs.budgetTier() != null
                ? prefs.budgetTier().name().toLowerCase(Locale.ROOT) + " budget"
                : "planned budget";

        List<TechnologyExplanation> result = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        for (CategoryRecommendation rec : recommendations) {
            if (rec == null || rec.category() == null || rec.recommendedChoice() == null) {
                continue;
            }
            List<String> discreteNames = extractDiscreteTechnologyNames(rec.category(), rec.recommendedChoice());
            for (String techName : discreteNames) {
                String dedupeKey = rec.category().name() + "::" + techName.toLowerCase(Locale.ROOT);
                if (!seenKeys.add(dedupeKey)) {
                    continue;
                }
                String id = "TECH-" + (result.size() + 1);
                result.add(buildSingleExplanation(
                        id,
                        techName,
                        rec.category(),
                        rec.rationale(),
                        projectLabel,
                        projectUseSummary,
                        timelineSummary,
                        budgetSummary
                ));
            }
        }

        return List.copyOf(result);
    }

    static List<String> extractDiscreteTechnologyNames(TechGuidanceCategory category, String recommendedChoice) {
        String lower = recommendedChoice.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>();

        switch (category) {
            case FRONTEND -> {
                if (lower.contains("react")) {
                    found.add("React");
                }
                if (lower.contains("next.js") || lower.contains("nextjs")) {
                    found.add("Next.js");
                }
                if (lower.contains("vue")) {
                    found.add("Vue 3");
                }
                if (lower.contains("typescript")) {
                    found.add("TypeScript");
                }
                if (lower.contains("vite")) {
                    found.add("Vite");
                }
                if (lower.contains("tailwind")) {
                    found.add("Tailwind CSS");
                }
                if (lower.contains("fastapi")) {
                    found.add("FastAPI");
                }
                if (lower.contains("jinja2")) {
                    found.add("Jinja2");
                }
                if (lower.contains("htmx")) {
                    found.add("HTMX");
                }
            }
            case BACKEND -> {
                if (lower.contains("java 21") || lower.matches(".*\\bjava\\b.*")) {
                    found.add("Java 21");
                }
                if (lower.contains("spring boot")) {
                    found.add("Spring Boot");
                }
                if (lower.contains("node.js") || lower.contains("node")) {
                    found.add("Node.js");
                }
                if (lower.contains("typescript")) {
                    found.add("TypeScript");
                }
                if (lower.contains("express")) {
                    found.add("Express");
                }
                if (lower.contains("fastify")) {
                    found.add("Fastify");
                }
                if (lower.contains("python")) {
                    found.add("Python");
                }
                if (lower.contains("fastapi")) {
                    found.add("FastAPI");
                }
                if (lower.contains("django")) {
                    found.add("Django");
                }
                if (lower.matches(".*\\bgo\\b.*")) {
                    found.add("Go");
                }
            }
            case DATABASE -> {
                if (lower.contains("stateless") || lower.contains("no database")) {
                    found.add("Stateless In-Memory Processing");
                }
                if (lower.contains("sqlite")) {
                    found.add("SQLite");
                }
                if (lower.contains("postgresql") || lower.contains("postgres")) {
                    found.add("PostgreSQL");
                }
                if (lower.contains("mysql")) {
                    found.add("MySQL");
                }
            }
            case SECURITY -> {
                if (lower.contains("clerk") || lower.contains("supabase auth") || lower.contains("managed auth")) {
                    found.add("Managed Authentication (Clerk / Supabase Auth)");
                }
                if (lower.contains("session") || lower.contains("jwt") || lower.contains("rbac")) {
                    found.add("Server-Verified Sessions & Role Access");
                }
                if (lower.contains("https") || lower.contains("tls")) {
                    found.add("HTTPS Encryption");
                }
                if (lower.contains("validation")) {
                    found.add("Server-Side Input Validation");
                }
                if (lower.contains("cors")) {
                    found.add("CORS Origin Allowlist");
                }
                if (lower.contains("secret")) {
                    found.add("Environment-Only Secrets");
                }
            }
            case TESTING -> {
                if (lower.contains("vitest")) {
                    found.add("Vitest");
                }
                if (lower.contains("junit")) {
                    found.add("JUnit 5");
                }
                if (lower.contains("mockmvc")) {
                    found.add("MockMvc");
                }
                if (lower.contains("pytest")) {
                    found.add("Pytest");
                }
                if (lower.contains("playwright")) {
                    found.add("Playwright");
                }
            }
            case DEPLOYMENT -> {
                if (lower.contains("docker")) {
                    found.add("Docker");
                }
                if (lower.contains("vercel") || lower.contains("cdn")) {
                    found.add("Static Web Hosting / CDN (Vercel)");
                }
                if (lower.contains("render") || lower.contains("railway") || lower.contains("fly.io")
                        || lower.contains("cloud run") || lower.contains("paas")) {
                    found.add("Managed Cloud Hosting (Render / Railway)");
                }
                if (lower.contains("github actions")) {
                    found.add("GitHub Actions");
                }
            }
        }

        if (found.isEmpty()) {
            for (String token : recommendedChoice.split("\\+")) {
                String clean = token.trim();
                if (!clean.isEmpty()) {
                    found.add(clean);
                }
            }
        }
        if (found.isEmpty()) {
            found.add(recommendedChoice.trim());
        }
        return List.copyOf(found);
    }

    private static TechnologyExplanation buildSingleExplanation(
            String id,
            String name,
            TechGuidanceCategory category,
            String categoryRationale,
            String projectLabel,
            String projectUseSummary,
            String timelineSummary,
            String budgetSummary
    ) {
        String key = name.toLowerCase(Locale.ROOT);
        if (key.equals("next.js") || key.equals("vue 3")) {
            return new TechnologyExplanation(
                    id, name, category,
                    key.equals("next.js")
                            ? "A full-stack React framework supporting server-rendered pages and SEO-friendly routes."
                            : "A progressive browser interface framework built around readable single-file templates.",
                    "Provides a structured alternative for " + projectLabel + " within a " + timelineSummary + ".",
                    "Renders the interactive browser pages and navigation routes for " + projectLabel + " (" + projectUseSummary + ").",
                    List.of("Built-in page routing and strong UI conventions", "Clear official guides for interactive forms"),
                    List.of("Adds framework conventions beyond a simple client-side bundler", "Server-rendering options add hosting trade-offs compared to static SPAs"),
                    key.equals("next.js")
                            ? "Next.js wraps React with built-in page navigation and optional server rendering so pages load fast and stay searchable."
                            : "Vue 3 groups each screen's HTML layout, logic, and styling in one readable file."
            );
        }
        if (key.equals("react")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A widely used library for building interactive web screens out of reusable visual pieces.",
                    "Lets you assemble pages quickly within a " + timelineSummary + " using well-documented building blocks.",
                    "Renders the customer-facing pages, forms, and interactive views for " + projectLabel + " (" + projectUseSummary + ").",
                    List.of("Huge ecosystem of ready-made form and layout examples", "Fast screen updates without full page reloads"),
                    List.of("Requires a separate build step to bundle files for browsers", "Leaves routing and styling choices up to you"),
                    "Think of React like Lego bricks for a website: you build small pieces like buttons and forms once, then snap them together to create every screen."
            );
        }
        if (key.equals("typescript")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "JavaScript with built-in labels that describe what kind of data each function and screen expects.",
                    "Catches typos and mismatched fields right in your code editor before you launch on a " + timelineSummary + ".",
                    "Checks that data sent between the screens and the server for " + projectLabel + " always matches the expected shape.",
                    List.of("Prevents common spelling and missing-field bugs early", "Makes editor autocomplete clear for beginners and teams"),
                    List.of("Adds an extra type-checking step compared to plain JavaScript", "Can feel slightly strict at first when defining data shapes"),
                    "TypeScript acts like a spellchecker for your app's data: if a screen expects a number or date and receives text by mistake, it warns you right away."
            );
        }
        if (key.equals("vite")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A fast development server and bundler that turns your frontend code into files any web browser can run.",
                    "Starts in seconds and refreshes changes instantly, saving hours during a " + timelineSummary + ".",
                    "Runs the local preview and builds the final browser package for " + projectLabel + ".",
                    List.of("Near-instant page refresh while editing screens", "Simple default configuration with minimal setup files"),
                    List.of("Focused strictly on browser apps rather than server-rendered pages", "Needs a separate backend service for APIs"),
                    "Vite is like an instant preview kitchen for website code: every edit you save shows up in the browser almost immediately, and when you're ready it packs everything neatly for publishing."
            );
        }
        if (key.equals("tailwind css")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A styling toolkit that applies colors, spacing, and mobile responsiveness using short utility names directly on elements.",
                    "Speeds up layout work without maintaining large separate style files under a " + timelineSummary + ".",
                    "Styles the layout, buttons, cards, and mobile views across " + projectLabel + ".",
                    List.of("Consistent spacing and responsive mobile layout out of the box", "Easy to tweak colors or padding in one place"),
                    List.of("HTML tags can look busy when many style classes sit on one element", "Takes a day or two to learn the short class names"),
                    "Instead of writing long separate style sheets and hunting for class names, Tailwind lets you write clear labels like 'rounded' or 'text-white' right where the button or card lives."
            );
        }
        if (key.equals("java 21")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A fast, strongly typed programming language built for reliable long-running server applications.",
                    "Matches your preferred language and prevents runtime surprises on a " + timelineSummary + ".",
                    "Powers the core business rules, validation checks, and request processing inside " + projectLabel + ".",
                    List.of("Clear errors and strong compiler checks before the server runs", "Modern record syntax keeps data models concise and safe"),
                    List.of("Uses more memory than tiny script servers", "More verbose than Python for very small one-file scripts"),
                    "Java 21 is like a well-organized factory floor with clear safety rules: every piece of data has a labeled container, making bugs easy to catch early."
            );
        }
        if (key.equals("spring boot")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A complete Java web framework that handles web routes, input checks, JSON responses, and configuration out of the box.",
                    "Eliminates boilerplate plumbing so one small server can serve " + projectLabel + " reliably within a " + timelineSummary + ".",
                    "Hosts the web endpoints, validates incoming requests, and coordinates backend work for " + projectLabel + ".",
                    List.of("Built-in input checking, error formatting, and OpenAPI docs", "One structured codebase without microservices overhead"),
                    List.of("Takes a few seconds longer to start up than lightweight scripting tools", "Large ecosystem can feel overwhelming if you customize everything at once"),
                    "Spring Boot gives your backend a ready-made frame—like a pre-wired house—so you only write the rules specific to your app instead of building basic plumbing from scratch."
            );
        }
        if (key.equals("node.js") || key.equals("express") || key.equals("fastify")) {
            return new TechnologyExplanation(
                    id, name, category,
                    name.equals("Node.js")
                            ? "A runtime environment that lets you run JavaScript and TypeScript code on a backend server."
                            : "A lightweight web framework for Node.js that receives web requests and sends back JSON responses.",
                    "Uses the same language as your browser code so you do not have to switch tools on a " + timelineSummary + ".",
                    "Handles API routes, form submissions, and backend checks for " + projectLabel + ".",
                    List.of("One shared language across frontend and backend", "Fast startup and simple folder setup for small budgets"),
                    List.of("Fewer built-in rules than Spring Boot or Django unless you add helper libraries", "Requires discipline to keep larger codebases organized"),
                    name + " lets you run your website's behind-the-scenes logic using the same JavaScript/TypeScript skills you use for the screens."
            );
        }
        if (key.equals("python") || key.equals("fastapi") || key.equals("django") || key.equals("jinja2") || key.equals("htmx")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A readable web tool in the Python ecosystem designed to build server endpoints or clean pages with minimal code.",
                    "Fits a " + timelineSummary + " and " + budgetSummary + " with clear readable syntax.",
                    "Implements server routes, data checks, or templates for " + projectLabel + " (" + projectUseSummary + ").",
                    List.of("Readable code with very little setup", "Great documentation for small focused web apps"),
                    List.of("Slower raw speed than Go or Java under heavy CPU load", "Package environment setup requires virtual environment hygiene"),
                    name + " focuses on keeping code short and easy to read so beginners and small teams can build features faster."
            );
        }
        if (key.equals("postgresql")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A dependable database that stores information in organized tables like linked spreadsheets.",
                    "Keeps records accurate without needing expensive distributed clusters under a " + budgetSummary + ".",
                    "Stores confirmed records, user data, and saved project items safely for " + projectLabel + ".",
                    List.of("Reliable free/starter cloud tiers available", "Protects against half-saved or broken records automatically"),
                    List.of("Needs a hosted database service and occasional schema updates", "Slightly heavier setup than single-file SQLite for tiny demos"),
                    "PostgreSQL works like a super-reliable set of linked spreadsheets that safely remembers information even when many people use the app at once."
            );
        }
        if (key.equals("sqlite")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "A lightweight database stored inside a single regular file right next to your app.",
                    "Costs nothing extra to host and needs zero database server setup on a " + budgetSummary + ".",
                    "Stores structured records cleanly for early single-server use in " + projectLabel + ".",
                    List.of("Zero cost and zero separate database server to manage", "Easy backups by copying one file"),
                    List.of("Built for one server at a time rather than multiple parallel backend servers", "Fewer multi-user access features than PostgreSQL"),
                    "SQLite is like keeping a neat notebook inside your app folder instead of renting a separate storage warehouse—great for simple apps on a small budget."
            );
        }
        if (key.contains("stateless")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "Processing each request immediately in memory without installing or paying for a database.",
                    "Avoids database setup, migrations, and backup headaches while matching " + projectLabel + "'s stateless MVP scope.",
                    "Analyzes user inputs and returns results immediately for " + projectLabel + " without saving long-term records.",
                    List.of("Zero database cost or migration maintenance", "Fastest path to launch within " + timelineSummary),
                    List.of("Users cannot save history across browser sessions unless exported", "Adding saved accounts later will require introducing a database"),
                    "Instead of building a filing cabinet right away, the app works like a calculator: you give it text, it gives you clean structured results immediately."
            );
        }
        if (key.contains("managed authentication") || key.contains("session") || key.contains("https")
                || key.contains("validation") || key.contains("cors") || key.contains("secrets")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "Built-in security guardrails that verify logins, encrypt traffic, block untrusted websites, and keep API keys private.",
                    "Protects user data and keys safely within a " + timelineSummary + " without writing fragile custom security code.",
                    "Secures form submissions, private keys, and access rules inside " + projectLabel + ".",
                    List.of("Prevents accidental API key leaks and malformed input crashes", "Follows proven web safety defaults out of the box"),
                    List.of("Hosted login providers have free-tier user caps if you grow very large", "Strict rules mean test URLs must be explicitly allowed in config"),
                    name + " acts like the lock on the front door and an envelope seal for messages—making sure secrets stay hidden and bad inputs are rejected safely."
            );
        }
        if (key.equals("vitest") || key.equals("junit 5") || key.equals("mockmvc") || key.equals("pytest") || key.equals("playwright")) {
            return new TechnologyExplanation(
                    id, name, category,
                    "An automated testing tool that checks whether your screens, buttons, or server endpoints still work after changes.",
                    "Gives fast feedback in seconds so fixes during a " + timelineSummary + " do not accidentally break existing features.",
                    "Automatically tests critical user flows, form validation, and outputs in " + projectLabel + ".",
                    List.of("Catches broken flows automatically before you publish", "Runs locally without manual clicking through every screen"),
                    List.of("Requires writing test cases alongside new features", "Mocks external services so live network checks still need a quick smoke test"),
                    name + " works like an automated checklist that clicks through or tests your code in seconds whenever you make an edit."
            );
        }
        if (key.equals("docker") || key.contains("managed cloud") || key.contains("static web") || key.contains("github actions")) {
            return new TechnologyExplanation(
                    id, name, category,
                    key.equals("docker")
                            ? "A packaging tool that bundles your app together with the exact runtime version it needs to run."
                            : "A cloud hosting service that publishes your app to a live HTTPS web link automatically.",
                    "Avoids manual server setup and keeps hosting affordable within a " + budgetSummary + " and " + timelineSummary + ".",
                    "Packages and serves the live screens or backend API for " + projectLabel + " to users and reviewers.",
                    List.of("Automatic HTTPS links and simple environment variable setup", "Same app package works locally and on live hosting"),
                    List.of("Free or starter hosting tiers may sleep after idle periods", "Custom server tuning is more limited than renting a raw server"),
                    key.equals("docker")
                            ? "Docker puts your app into a sealed shipping box with everything it needs inside, so it runs on live servers the exact same way it runs on your laptop."
                            : name + " publishes your app to a real website address with automatic security certificates so anyone can open it in a browser."
            );
        }

        // Plain-language fallback for any custom or AI-suggested technology name
        return new TechnologyExplanation(
                id,
                name,
                category,
                name + " is a focused software tool used in the " + category.name().toLowerCase(Locale.ROOT) + " layer of an application.",
                categoryRationale != null && !categoryRationale.isBlank()
                        ? categoryRationale
                        : "Selected to fit your " + timelineSummary + " and " + budgetSummary + " cleanly.",
                "Supports the " + category.name().toLowerCase(Locale.ROOT) + " needs of " + projectLabel + " (" + projectUseSummary + ").",
                List.of("Fits the scope of " + projectLabel + " without extra infrastructure layers", "Well supported by community examples and AI coding assistants"),
                List.of("May need tuning or migration if project requirements expand far beyond MVP scope", "Still relies on clear client sign-off on open decisions"),
                "In plain terms, " + name + " handles one clear job in the " + category.name().toLowerCase(Locale.ROOT)
                        + " part of your app so the team does not have to build that plumbing from scratch."
        );
    }

    private static String resolveProjectLabel(BriefAnalysisResponse brief) {
        if (brief != null && brief.draftBrief() != null && brief.draftBrief().title() != null
                && !brief.draftBrief().title().isBlank()) {
            return brief.draftBrief().title().trim();
        }
        return "this project";
    }

    private static String resolveProjectUseContext(BriefAnalysisResponse brief) {
        if (brief == null) {
            return "core project workflows";
        }
        List<String> highlights = new ArrayList<>();
        if (brief.deliverables() != null) {
            for (Deliverable del : brief.deliverables()) {
                if (del != null && del.confirmed() && del.description() != null && !del.description().isBlank()) {
                    highlights.add(del.description().trim());
                }
                if (highlights.size() >= 2) {
                    break;
                }
            }
        }
        if (highlights.isEmpty() && brief.confirmedRequirements() != null) {
            for (Requirement req : brief.confirmedRequirements()) {
                if (req != null && req.description() != null && !req.description().isBlank()) {
                    highlights.add(req.description().trim());
                }
                if (highlights.size() >= 2) {
                    break;
                }
            }
        }
        return highlights.isEmpty() ? "core project workflows" : String.join(" and ", highlights);
    }
}
