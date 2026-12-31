package harvestfestival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.lang.reflect.AccessFlag;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Enforces Wave 1 modular package boundaries, visibility, and acyclic system DAG invariants. */
class ArchitectureBoundaryTest {
    private static final String ROOT_PACKAGE = "harvestfestival";
    private static final String CORE_PACKAGE = "harvestfestival.core";

    private static final Set<String> APPROVED_PACKAGES = Set.of(
            "harvestfestival",
            "harvestfestival.core",
            "harvestfestival.calendar",
            "harvestfestival.calendar.client",
            "harvestfestival.calendar.command",
            "harvestfestival.calendar.mixin",
            "harvestfestival.economy",
            "harvestfestival.economy.command",
            "harvestfestival.shipping",
            "harvestfestival.shipping.client",
            "harvestfestival.player",
            "harvestfestival.player.client",
            "harvestfestival.player.command",
            "harvestfestival.player.mixin",
            "harvestfestival.tools",
            "harvestfestival.tools.mixin",
            "harvestfestival.crops",
            "harvestfestival.crops.mixin",
            "harvestfestival.town",
            "harvestfestival.npcs",
            "harvestfestival.npcs.client",
            "harvestfestival.quests",
            "harvestfestival.quests.client",
            "harvestfestival.shops",
            "harvestfestival.shops.client",
            "harvestfestival.knowledge",
            "harvestfestival.knowledge.client",
            "harvestfestival.buildings",
            "harvestfestival.buildings.client",
            "harvestfestival.gathering",
            "harvestfestival.animals",
            "harvestfestival.animals.client",
            "harvestfestival.mining",
            "harvestfestival.mining.client",
            "harvestfestival.mining.command"
    );

    private static final Set<String> ROOT_BOOTSTRAP_CLASSES = Set.of(
            "HarvestFestival",
            "CreativeTabs"
    );

    private static final Pattern MIXINS_CONFIG_PATTERN =
            Pattern.compile("(?ms)\\[\\[mixins\\]\\]\\s*config\\s*=\\s*\"([^\"]+)\"");

    // Approved system DAG from docs/DEPENDENCIES.md (system name -> allowed target system names).
    private static final Map<String, Set<String>> ALLOWED_SYSTEM_DEPENDENCIES = Map.ofEntries(
            Map.entry("core", Set.of()),
            Map.entry("calendar", Set.of("core")),
            Map.entry("economy", Set.of("core")),
            Map.entry("shipping", Set.of("core", "calendar", "economy")),
            Map.entry("player", Set.of("core", "calendar")),
            Map.entry("tools", Set.of("core", "calendar", "player")),
            Map.entry("crops", Set.of("core", "calendar")),
            Map.entry("town", Set.of("core")),
            Map.entry("npcs", Set.of("core", "calendar", "economy", "player", "town")),
            Map.entry("quests", Set.of("core", "calendar", "economy", "player", "npcs")),
            Map.entry("shops", Set.of("core", "calendar", "economy", "player", "town", "npcs", "quests", "buildings", "shipping")),
            Map.entry("knowledge", Set.of(
                    "core", "calendar", "economy", "shipping", "player", "tools", "crops",
                    "town", "npcs", "quests", "shops", "buildings", "gathering", "animals", "mining")),
            Map.entry("buildings", Set.of("core", "calendar", "economy", "player", "town", "npcs")),
            Map.entry("gathering", Set.of("core", "calendar", "tools", "town")),
            Map.entry("animals", Set.of("core", "calendar", "economy", "player", "crops", "tools")),
            Map.entry("mining", Set.of("core", "calendar", "tools", "town"))
    );

    private static final Pattern DESCRIPTOR_CLASS_PATTERN =
            Pattern.compile("L(harvestfestival(?:/[a-z0-9_]+)*/[A-Za-z0-9_$]+)[;<]");
    private static final Pattern SOURCE_PACKAGE_PATTERN =
            Pattern.compile("(?m)^\\s*package\\s+([a-zA-Z0-9_.]+)\\s*;");
    private static final Pattern SOURCE_IMPORT_CLASS_PATTERN =
            Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?(harvestfestival(?:\\.[a-z0-9_]+)*)\\.([A-Z][A-Za-z0-9_]*)(?:\\.[A-Za-z0-9_*]+)?\\s*;");
    private static final Pattern SOURCE_IMPORT_WILDCARD_PATTERN =
            Pattern.compile("(?m)^\\s*import\\s+(harvestfestival(?:\\.[a-z0-9_]+)*)\\.\\*\\s*;");
    private static final Pattern SOURCE_QUALIFIED_TYPE_PATTERN =
            Pattern.compile("\\b(harvestfestival(?:\\.[a-z0-9_]+)*)\\.([A-Z][A-Za-z0-9_]*)");

    private static Path projectRoot;
    private static Map<String, ClassModel> bytecodeModels;
    private static Map<String, String> sourceContents;
    private static Set<Dependency> allDependencies;

    @BeforeAll
    static void scanProject() throws IOException {
        projectRoot = findProjectRoot();
        Path classesRoot = projectRoot.resolve("build/classes/java/main/harvestfestival");
        Path sourcesRoot = projectRoot.resolve("src/main/java/harvestfestival");

        bytecodeModels = loadBytecodeModels(classesRoot);
        sourceContents = loadSourceFiles(sourcesRoot);

        assertTrue(bytecodeModels.size() >= 200,
                "Expected at least 200 compiled classes under " + classesRoot + ", found " + bytecodeModels.size());
        assertTrue(sourceContents.size() >= 100,
                "Expected at least 100 Java source files under " + sourcesRoot + ", found " + sourceContents.size());

        var deps = new TreeSet<Dependency>();
        collectBytecodeDependencies(deps);
        collectSourceDependencies(deps);
        allDependencies = Set.copyOf(deps);
    }

    @Test
    void allProductionClassesAndSourcesBelongToApprovedPackages() {
        var unapprovedPackages = new TreeSet<String>();
        var rootTopLevelClasses = new TreeSet<String>();

        for (String internalName : bytecodeModels.keySet()) {
            String pkg = packageOf(internalName);
            if (!APPROVED_PACKAGES.contains(pkg)) {
                unapprovedPackages.add(pkg + " (bytecode: " + internalName + ")");
            }
            if (ROOT_PACKAGE.equals(pkg)) {
                rootTopLevelClasses.add(topLevelSimpleName(simpleNameOf(internalName)));
            }
        }

        for (String relPath : sourceContents.keySet()) {
            String pkg = extractSourcePackage(relPath, sourceContents.get(relPath));
            if (!APPROVED_PACKAGES.contains(pkg)) {
                unapprovedPackages.add(pkg + " (source: " + relPath + ")");
            }
            if (ROOT_PACKAGE.equals(pkg)) {
                String fileName = Path.of(relPath).getFileName().toString();
                rootTopLevelClasses.add(fileName.substring(0, fileName.length() - ".java".length()));
            }
        }

        assertTrue(unapprovedPackages.isEmpty(),
                "Unapproved production packages found: " + unapprovedPackages);

        var unexpectedRootClasses = new TreeSet<>(rootTopLevelClasses);
        unexpectedRootClasses.removeAll(ROOT_BOOTSTRAP_CLASSES);
        assertTrue(unexpectedRootClasses.isEmpty(),
                "Root package must only contain bootstrap/composition classes: " + unexpectedRootClasses);
    }

    @Test
    void noSubpackageDependsOnRootBootstrapPackage() {
        var violations = new TreeSet<String>();
        for (Dependency dep : allDependencies) {
            if (!ROOT_PACKAGE.equals(dep.srcPkg()) && ROOT_PACKAGE.equals(dep.dstPkg())) {
                violations.add(dep.describe());
            }
        }
        assertTrue(violations.isEmpty(),
                "Subpackages must never depend on root package 'harvestfestival': " + violations);
    }

    @Test
    void coreHasZeroDependenciesOnOtherModPackages() {
        var coreClasses = new TreeSet<String>();
        for (String internalName : bytecodeModels.keySet()) {
            if (CORE_PACKAGE.equals(packageOf(internalName))) {
                coreClasses.add(topLevelSimpleName(simpleNameOf(internalName)));
            }
        }
        assertTrue(coreClasses.contains("HfCore"), "Missing HfCore in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("OwnerAttachmentSync"), "Missing OwnerAttachmentSync in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("HfTags"), "Missing HfTags in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("SoilContract"), "Missing SoilContract in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("SickleContract"), "Missing SickleContract in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("SmashableContract"), "Missing SmashableContract in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("BasketContract"), "Missing BasketContract in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("SizeableContract"), "Missing SizeableContract in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("SizeableSize"), "Missing SizeableSize in " + CORE_PACKAGE);
        assertTrue(coreClasses.contains("EventTrigger"), "Missing EventTrigger in " + CORE_PACKAGE);

        var violations = new TreeSet<String>();
        for (Dependency dep : allDependencies) {
            if (CORE_PACKAGE.equals(dep.srcPkg()) && !CORE_PACKAGE.equals(dep.dstPkg())) {
                violations.add(dep.describe());
            }
        }
        assertTrue(violations.isEmpty(),
                "harvestfestival.core must have zero dependencies on other mod packages: " + violations);
    }

    @Test
    void internalSubpackagesAndVisibilityAreEncapsulated() {
        var violations = new TreeSet<String>();

        for (Dependency dep : allDependencies) {
            String srcPkg = dep.srcPkg();
            String dstPkg = dep.dstPkg();

            if (dstPkg.endsWith(".client")) {
                violations.add("Direct reference to .client internal subpackage: " + dep.describe());
            }
            if (dstPkg.endsWith(".mixin")) {
                String owningSystemPkg = parentPackageOf(dstPkg);
                if (!srcPkg.equals(owningSystemPkg)) {
                    violations.add("External reference to .mixin subpackage: " + dep.describe());
                }
            }
            if (srcPkg.endsWith(".mixin")) {
                String owningSystemPkg = parentPackageOf(srcPkg);
                if (!dstPkg.equals(owningSystemPkg) && !CORE_PACKAGE.equals(dstPkg)) {
                    violations.add("Mixin subpackage references non-owning system package: " + dep.describe());
                }
            }
            if (dstPkg.endsWith(".command") && !ROOT_PACKAGE.equals(srcPkg) && !srcPkg.endsWith(".command")) {
                violations.add("Non-command package references .command subpackage: " + dep.describe());
            }
        }

        // Verify all cross-package bytecode targets are public.
        for (var entry : bytecodeModels.entrySet()) {
            String srcInternal = entry.getKey();
            String srcPkg = packageOf(srcInternal);
            for (String dstInternal : extractBytecodeRefs(entry.getValue())) {
                String dstPkg = packageOf(dstInternal);
                if (!srcPkg.equals(dstPkg)) {
                    ClassModel target = bytecodeModels.get(dstInternal);
                    if (target == null) {
                        violations.add("Missing compiled target class " + dstInternal + " referenced by " + srcInternal);
                    } else if (!target.flags().has(AccessFlag.PUBLIC)) {
                        violations.add("Non-public cross-package target: "
                                + srcInternal.replace('/', '.') + " -> " + dstInternal.replace('/', '.'));
                    }
                }
            }
        }

        // Verify no reflection bypasses visibility in production sources.
        for (var entry : sourceContents.entrySet()) {
            String stripped = stripCommentsAndLiterals(entry.getValue());
            if (stripped.contains("Class.forName") || stripped.contains("setAccessible")) {
                violations.add("Forbidden reflection usage in production source: " + entry.getKey());
            }
        }

        assertTrue(violations.isEmpty(),
                "Encapsulation or visibility violations detected:\n" + String.join("\n", violations));
    }

    @Test
    void everyMixinClassIsDeclaredInItsOwningSystemMixinConfig() throws IOException {
        Path resourcesDir = projectRoot.resolve("src/main/resources");
        assertFalse(Files.exists(resourcesDir.resolve("harvestfestival.mixins.json")),
                "Legacy harvestfestival.mixins.json must be removed once per-system mixin configs are active");

        Path modsTomlPath = projectRoot.resolve("src/main/templates/META-INF/neoforge.mods.toml");
        String modsToml = Files.readString(modsTomlPath, StandardCharsets.UTF_8);
        Matcher m = MIXINS_CONFIG_PATTERN.matcher(modsToml);
        var configNames = new ArrayList<String>();
        while (m.find()) {
            configNames.add(m.group(1));
        }
        assertEquals(4, configNames.size(), "Expected 4 per-system [[mixins]] configs in neoforge.mods.toml: " + configNames);

        var declaredMixins = new TreeSet<String>();
        for (String configName : configNames) {
            Path configPath = resourcesDir.resolve(configName);
            assertTrue(Files.isRegularFile(configPath), "Missing mixin config: " + configPath);
            JsonObject json = JsonParser.parseString(Files.readString(configPath, StandardCharsets.UTF_8)).getAsJsonObject();
            String pkg = json.get("package").getAsString();
            assertTrue(APPROVED_PACKAGES.contains(pkg) && pkg.endsWith(".mixin"),
                    "Mixin config " + configName + " has invalid package: " + pkg);
            for (String section : List.of("mixins", "client")) {
                if (json.has(section)) {
                    for (JsonElement elem : json.getAsJsonArray(section)) {
                        String fqcn = pkg + "." + elem.getAsString();
                        assertTrue(declaredMixins.add(fqcn), "Duplicate mixin declaration: " + fqcn);
                    }
                }
            }
        }

        var actualMixins = new TreeSet<String>();
        for (String relPath : sourceContents.keySet()) {
            String pkg = extractSourcePackage(relPath, sourceContents.get(relPath));
            if (pkg.endsWith(".mixin")) {
                String fileName = Path.of(relPath).getFileName().toString();
                String simple = fileName.substring(0, fileName.length() - ".java".length());
                actualMixins.add(pkg + "." + simple);
            }
        }

        assertEquals(actualMixins, declaredMixins,
                "Declared per-system mixins must match actual .mixin source files 1-to-1");
    }

    @Test
    void packageDependenciesRespectApprovedDag() {
        var violations = new TreeSet<String>();

        for (Dependency dep : allDependencies) {
            String srcPkg = dep.srcPkg();
            String dstPkg = dep.dstPkg();

            if (ROOT_PACKAGE.equals(srcPkg)) {
                continue;
            }

            String srcSys = systemOf(srcPkg);
            String dstSys = systemOf(dstPkg);
            if (srcSys.equals(dstSys)) {
                continue;
            }

            if (isAllowedInDag(srcPkg, srcSys, dstSys)) {
                continue;
            }

            violations.add(dep.describe() + " (system edge " + srcSys + " -> " + dstSys + " not in DAG)");
        }

        assertTrue(violations.isEmpty(),
                "Forbidden cross-system dependencies detected:\n" + String.join("\n", violations));
    }

    @Test
    void systemGraphIsStrictlyAcyclic() {
        // Self-check that the cycle detector actually catches non-trivial cycles.
        Map<String, Set<String>> synthetic = Map.of(
                "a", Set.of("b"),
                "b", Set.of("c"),
                "c", Set.of("a"));
        assertFalse(findCycles(synthetic).isEmpty(), "Cycle detector failed self-check on synthetic cycle");

        var systemGraph = new TreeMap<String, Set<String>>();
        for (String sys : ALLOWED_SYSTEM_DEPENDENCIES.keySet()) {
            systemGraph.put(sys, new TreeSet<>());
        }

        for (Dependency dep : allDependencies) {
            String srcPkg = dep.srcPkg();
            String dstPkg = dep.dstPkg();
            if (ROOT_PACKAGE.equals(srcPkg)) {
                continue;
            }

            String srcSys = systemOf(srcPkg);
            String dstSys = systemOf(dstPkg);
            if (!srcSys.equals(dstSys)) {
                systemGraph.computeIfAbsent(srcSys, k -> new TreeSet<>()).add(dstSys);
            }
        }

        List<List<String>> cycles = findCycles(systemGraph);
        assertTrue(cycles.isEmpty(), "Unexpected system dependency cycles detected: " + cycles);
    }

    private static boolean isAllowedInDag(String srcPkg, String srcSys, String dstSys) {
        if ("harvestfestival.calendar.client".equals(srcPkg) && "economy".equals(dstSys)) {
            return true;
        }
        Set<String> allowed = ALLOWED_SYSTEM_DEPENDENCIES.get(srcSys);
        return allowed != null && allowed.contains(dstSys);
    }

    private static List<List<String>> findCycles(Map<String, Set<String>> graph) {
        var state = new HashMap<String, Integer>(); // 0/absent=unvisited, 1=visiting, 2=visited
        var stack = new ArrayList<String>();
        var cycles = new ArrayList<List<String>>();

        var nodes = new TreeSet<>(graph.keySet());
        for (String node : nodes) {
            if (state.getOrDefault(node, 0) == 0) {
                dfsCycles(node, graph, state, stack, cycles);
            }
        }
        return cycles;
    }

    private static void dfsCycles(
            String node,
            Map<String, Set<String>> graph,
            Map<String, Integer> state,
            List<String> stack,
            List<List<String>> cycles) {
        state.put(node, 1);
        stack.add(node);

        for (String next : graph.getOrDefault(node, Set.of())) {
            int nextState = state.getOrDefault(next, 0);
            if (nextState == 1) {
                int idx = stack.indexOf(next);
                var cycle = new ArrayList<>(stack.subList(idx, stack.size()));
                cycle.add(next);
                cycles.add(cycle);
            } else if (nextState == 0) {
                dfsCycles(next, graph, state, stack, cycles);
            }
        }

        stack.remove(stack.size() - 1);
        state.put(node, 2);
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/java/harvestfestival"))
                    && Files.isDirectory(dir.resolve("build/classes/java/main/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root containing src/main/java/harvestfestival and build/classes/java/main/harvestfestival from "
                + Path.of("").toAbsolutePath());
        return null;
    }

    private static Map<String, ClassModel> loadBytecodeModels(Path classesDir) throws IOException {
        var cf = ClassFile.of();
        var models = new TreeMap<String, ClassModel>();
        try (var walk = Files.walk(classesDir)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".class")).sorted().toList()) {
                ClassModel model = cf.parse(file);
                String internalName = model.thisClass().asInternalName();
                models.put(internalName, model);
            }
        }
        return models;
    }

    private static Map<String, String> loadSourceFiles(Path sourcesDir) throws IOException {
        var contents = new TreeMap<String, String>();
        try (var walk = Files.walk(sourcesDir)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                String rel = projectRoot.relativize(file).toString().replace('\\', '/');
                contents.put(rel, Files.readString(file, StandardCharsets.UTF_8));
            }
        }
        return contents;
    }

    private static void collectBytecodeDependencies(Set<Dependency> out) {
        for (var entry : bytecodeModels.entrySet()) {
            String srcInternal = entry.getKey();
            String srcPkg = packageOf(srcInternal);
            String srcClass = simpleNameOf(srcInternal);
            for (String dstInternal : extractBytecodeRefs(entry.getValue())) {
                String dstPkg = packageOf(dstInternal);
                if (!srcPkg.equals(dstPkg)) {
                    out.add(new Dependency("bytecode", srcPkg, srcClass, dstPkg, simpleNameOf(dstInternal)));
                }
            }
        }
    }

    private static Set<String> extractBytecodeRefs(ClassModel model) {
        String selfInternal = model.thisClass().asInternalName();
        var refs = new LinkedHashSet<String>();
        for (PoolEntry entry : model.constantPool()) {
            if (entry instanceof ClassEntry ce) {
                String name = ce.asInternalName();
                if (name.startsWith("[")) {
                    extractDescriptorRefs(name, refs);
                } else if (name.startsWith("harvestfestival/")) {
                    refs.add(name);
                }
            } else if (entry instanceof Utf8Entry ue) {
                String s = ue.stringValue();
                if (s.contains("Lharvestfestival/")) {
                    extractDescriptorRefs(s, refs);
                }
            }
        }
        refs.remove(selfInternal);
        return refs;
    }

    private static void extractDescriptorRefs(String text, Set<String> out) {
        Matcher m = DESCRIPTOR_CLASS_PATTERN.matcher(text);
        while (m.find()) {
            out.add(m.group(1));
        }
    }

    private static void collectSourceDependencies(Set<Dependency> out) {
        for (var entry : sourceContents.entrySet()) {
            String relPath = entry.getKey();
            String stripped = stripCommentsAndLiterals(entry.getValue());
            String srcPkg = extractSourcePackage(relPath, stripped);
            String fileName = Path.of(relPath).getFileName().toString();
            String srcClass = fileName.substring(0, fileName.length() - ".java".length());

            Matcher importClass = SOURCE_IMPORT_CLASS_PATTERN.matcher(stripped);
            while (importClass.find()) {
                String dstPkg = importClass.group(1);
                String dstClass = importClass.group(2);
                if (!srcPkg.equals(dstPkg)) {
                    out.add(new Dependency("source-import", srcPkg, srcClass, dstPkg, dstClass));
                }
            }

            Matcher importWildcard = SOURCE_IMPORT_WILDCARD_PATTERN.matcher(stripped);
            while (importWildcard.find()) {
                String dstPkg = importWildcard.group(1);
                if (!srcPkg.equals(dstPkg)) {
                    out.add(new Dependency("source-import", srcPkg, srcClass, dstPkg, "*"));
                }
            }

            Matcher qualified = SOURCE_QUALIFIED_TYPE_PATTERN.matcher(stripped);
            while (qualified.find()) {
                String dstPkg = qualified.group(1);
                String dstClass = qualified.group(2);
                if (!srcPkg.equals(dstPkg)) {
                    out.add(new Dependency("source-ref", srcPkg, srcClass, dstPkg, dstClass));
                }
            }
        }
    }

    private static String extractSourcePackage(String relPath, String source) {
        Matcher m = SOURCE_PACKAGE_PATTERN.matcher(source);
        assertTrue(m.find(), "Missing package declaration in " + relPath);
        return m.group(1);
    }

    private static String stripCommentsAndLiterals(String src) {
        StringBuilder sb = new StringBuilder(src.length());
        int n = src.length();
        int i = 0;
        while (i < n) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                i += 2;
                while (i < n && src.charAt(i) != '\n') {
                    i++;
                }
                sb.append('\n');
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < n && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) {
                    if (src.charAt(i) == '\n') {
                        sb.append('\n');
                    }
                    i++;
                }
                i = Math.min(n, i + 2);
                sb.append(' ');
            } else if (c == '"' && i + 2 < n && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"') {
                i += 3;
                while (i + 2 < n && !(src.charAt(i) == '"' && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"')) {
                    if (src.charAt(i) == '\\' && i + 1 < n) {
                        i += 2;
                    } else {
                        if (src.charAt(i) == '\n') {
                            sb.append('\n');
                        }
                        i++;
                    }
                }
                i = Math.min(n, i + 3);
                sb.append("\"\"");
            } else if (c == '"') {
                i++;
                while (i < n && src.charAt(i) != '"') {
                    if (src.charAt(i) == '\\' && i + 1 < n) {
                        i += 2;
                    } else {
                        i++;
                    }
                }
                i = Math.min(n, i + 1);
                sb.append("\"\"");
            } else if (c == '\'') {
                i++;
                while (i < n && src.charAt(i) != '\'') {
                    if (src.charAt(i) == '\\' && i + 1 < n) {
                        i += 2;
                    } else {
                        i++;
                    }
                }
                i = Math.min(n, i + 1);
                sb.append("''");
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    private static String packageOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash).replace('/', '.');
    }

    private static String simpleNameOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? internalName : internalName.substring(slash + 1);
    }

    private static String topLevelSimpleName(String simpleName) {
        int dollar = simpleName.indexOf('$');
        return dollar < 0 ? simpleName : simpleName.substring(0, dollar);
    }

    private static String parentPackageOf(String pkg) {
        int dot = pkg.lastIndexOf('.');
        return dot < 0 ? pkg : pkg.substring(0, dot);
    }

    private static String systemOf(String pkg) {
        if (ROOT_PACKAGE.equals(pkg)) {
            return ROOT_PACKAGE;
        }
        String rest = pkg.substring(ROOT_PACKAGE.length() + 1);
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    private record Dependency(String kind, String srcPkg, String srcClass, String dstPkg, String dstClass)
            implements Comparable<Dependency> {
        @Override
        public int compareTo(Dependency o) {
            int c = srcPkg.compareTo(o.srcPkg);
            if (c != 0) return c;
            c = srcClass.compareTo(o.srcClass);
            if (c != 0) return c;
            c = dstPkg.compareTo(o.dstPkg);
            if (c != 0) return c;
            c = dstClass.compareTo(o.dstClass);
            if (c != 0) return c;
            return kind.compareTo(o.kind);
        }

        String describe() {
            return "[" + kind + "] " + srcPkg + "." + srcClass + " -> " + dstPkg + "." + dstClass;
        }
    }
}
