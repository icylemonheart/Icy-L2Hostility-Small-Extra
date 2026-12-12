package com.icyl2extra.hostility;

import com.mojang.logging.LogUtils;
import dev.xkmc.l2hostility.content.config.EntityConfig;
import dev.xkmc.l2hostility.init.L2Hostility;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import top.theillusivec4.curios.api.CuriosApi;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

/**
 * 莱特兰恶意等级 / Curios 实体栏位 / 生效名单 数据包生成器。
 *
 * <p>数据包由配置文件 {@code config/icy_l2hostility_small_extra/hostility_overrides.properties}
 * 驱动，分为五层：
 * <ul>
 *   <li>第 0 层：实体清单（完整 ID），自动为这些实体注册 Curios 栏位</li>
 *   <li>第 1 层：按模组命名空间批量导入该模组全部生物实体到第 0 层</li>
 *   <li>第 2 层：默认难度配置 + 单实体覆盖</li>
 *   <li>第 3 层：特质（traits）分组</li>
 *   <li>第 4 层：领主随从（asMaster）分组</li>
 * </ul>
 */
public final class HostilityOverrides {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String PACK_ID = "icy_l2hostility_small_extra/hostility_overrides";
    private static final int PACK_FORMAT = 15;
    private static final String DEFAULT_TRAIT_NS = "l2hostility:";
    /** 本模组生成的实体配置在 l2library 配置表中的 ResourceLocation，供 mixin 保证覆盖顺序 */
    private static volatile List<ResourceLocation> overrideKeys = List.of();

    public static List<ResourceLocation> overrideKeys() {
        return overrideKeys;
    }

    private HostilityOverrides() {
    }

    public static void init() {
        try {
            Path dir = configDir();
            Path file = dir.resolve("hostility_overrides.properties");
            if (!Files.exists(file)) {
                Files.createDirectories(dir);
                writeDefaultConfig(file);
                LOGGER.info("已生成莱特兰恶意覆盖默认配置: {}", file);
            }
        } catch (Exception e) {
            LOGGER.error("莱特兰恶意覆盖配置初始化失败", e);
        }
    }

    /** 服务端启动自检：确认生成的数据包被资源管理器读到，并核对莱特兰实际生效的配置 */
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        try {
            var found = event.getServer().getResourceManager()
                    .listResources("l2hostility_config", rl -> true);
            List<String> ids = found.keySet().stream().map(Object::toString).sorted().toList();
            LOGGER.info("数据包自检: 服务器可见 l2hostility_config 文件 {} 个 -> {}", ids.size(), ids);
        } catch (Exception e) {
            LOGGER.warn("数据包自检失败", e);
        }
        try {
            checkAppliedConfig();
        } catch (Exception e) {
            LOGGER.warn("莱特兰配置自检失败", e);
        }
    }

    /** 打印莱特兰最终合并后的实体配置，用于确认本模组生成的配置是否真正生效 */
    private static void checkAppliedConfig() throws IOException {
        HostilityConfigData data = loadConfig(configFile());
        EntityConfig merged = L2Hostility.ENTITY.getMerged();
        for (String id : data.configs().keySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                LOGGER.info("莱特兰配置自检: {} -> 实体不存在，配置被跳过", id);
                continue;
            }
            EntityConfig.Config cfg = merged.get(BuiltInRegistries.ENTITY_TYPE.get(rl));
            if (cfg == null) {
                LOGGER.info("莱特兰配置自检: {} -> 无实体配置（未生效）", id);
                continue;
            }
            var diff = cfg.difficulty();
            LOGGER.info("莱特兰配置自检: {} -> min={}, base={}, minSpawnLevel={}, traits={}, maxTraitCount={}",
                    id, diff.min(), diff.base(), cfg.minSpawnLevel, cfg.traits().size(), cfg.maxTraitCount);
        }
    }

    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;

        Path dir = configDir();
        Path packRoot = dir.resolve("hostility_overrides_pack");
        try {
            HostilityConfigData data = loadConfig(dir.resolve("hostility_overrides.properties"));
            generatePack(packRoot, data);
        } catch (Exception e) {
            LOGGER.error("莱特兰恶意覆盖数据包生成失败", e);
            return;
        }

        try {
            if (!Files.exists(packRoot.resolve("pack.mcmeta"))) return;
            Pack.ResourcesSupplier supplier = id -> new PathPackResources(id, packRoot, false);
            var pack = Pack.readMetaAndCreate(PACK_ID,
                    Component.literal("莱特兰恶意等级 & Curios 栏位覆盖"),
                    true, supplier,
                    PackType.SERVER_DATA, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) {
                event.addRepositorySource(c -> c.accept(pack));
            } else {
                LOGGER.warn("莱特兰恶意覆盖数据包创建失败");
            }
        } catch (Exception e) {
            LOGGER.error("莱特兰恶意覆盖数据包注册失败", e);
        }
    }

    private static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("icy_l2hostility_small_extra");
    }

    public static Path configFile() {
        return configDir().resolve("hostility_overrides.properties");
    }

    public static void applyTextAndReload(net.minecraft.server.MinecraftServer server, String text) {
        try {
            Path file = configFile();
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
            Path packRoot = configDir().resolve("hostility_overrides_pack");
            generatePack(packRoot, loadConfig(file));
            LOGGER.info("已根据界面配置重新生成数据包，准备重载");
        } catch (Exception e) {
            LOGGER.error("应用界面配置失败", e);
            return;
        }
        server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "reload"));
    }

    // ==================== 数据结构 ====================

    private record TraitEntry(String id, int free, int min, boolean cap,
                              Integer condLv, Float condChance, String condId) {
    }

    /** 饰品池：同一栏位中的一件饰品及其附魔、概率、等级、权重 */
    private record ItemEntrySpec(String item, List<String> enchants, double chance, int level, int weight) {
    }

    private record ItemPoolSpec(String slot, ItemEntrySpec entry) {
    }

    private record MinionSpec(String type, int cooldown, int maxCount, int spawnRange,
                              double linkDistance, int minLevel, double maxHealthPercentage,
                              boolean copyLevel, boolean copyTrait, boolean protectMaster,
                              boolean discardOnUnlink) {
    }

    private record MasterSpec(int spawnInterval, int maxTotalCount, List<MinionSpec> minions) {
    }

    private static final class EntityCfg {
        final String id;
        Integer base;
        Integer min;
        Double scale;
        Double variation;
        Double healthScale;
        Double attackScale;
        Double applyChance;
        Double traitChance;
        Double suppression;
        Integer minSpawnLevel;
        Integer maxLevel;
        Integer maxTraitCount;
        Boolean presetTraitsOnly;
        final List<String> blacklist = new ArrayList<>();
        final List<TraitEntry> traits = new ArrayList<>();
        final List<ItemPoolSpec> items = new ArrayList<>();
        MasterSpec master;

        EntityCfg(String id) {
            this.id = id;
        }
    }

    private record HostilityConfigData(
            List<String> entities,
            Map<String, EntityCfg> configs,
            List<String> curiosSlots,
            List<String> levelWhitelist,
            List<String> levelBlacklist
    ) {
    }

    // ==================== 配置加载 ====================

    private static HostilityConfigData loadConfig(Path file) throws IOException {
        if (!Files.exists(file)) {
            writeDefaultConfig(file);
        }

        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        }

        TreeMap<Integer, String> layer0 = new TreeMap<>();
        List<String> mods = new ArrayList<>();
        List<String> slotBase = new ArrayList<>();
        List<String> slotAdd = new ArrayList<>();
        List<String> slotRemove = new ArrayList<>();
        Map<String, String> defaults = new LinkedHashMap<>();
        List<String[]> entityFields = new ArrayList<>();
        List<String[]> blacklistFields = new ArrayList<>();
        TreeMap<Integer, String> traitGroups = new TreeMap<>();
        TreeMap<Integer, String> masterGroups = new TreeMap<>();
        TreeMap<Integer, String> curioGroups = new TreeMap<>();
        int masterInterval = 40;
        int masterMax = 100;
        List<String> levelWhitelist = new ArrayList<>();
        List<String> levelBlacklist = new ArrayList<>();

        for (String rawKey : props.stringPropertyNames()) {
            String k = rawKey.trim();
            String v = props.getProperty(rawKey).trim();

            if (k.equals("mods")) {
                mods.addAll(splitCsv(v));
            } else if (k.equals("curios.slots")) {
                slotBase = splitCsv(v);
            } else if (k.equals("curios.slots.add")) {
                slotAdd = splitCsv(v);
            } else if (k.equals("curios.slots.remove")) {
                slotRemove = splitCsv(v);
            } else if (k.startsWith("curios.")) {
                String idx = k.substring("curios.".length());
                if (idx.matches("\\d+")) curioGroups.put(Integer.parseInt(idx), v);
            } else if (k.startsWith("default.")) {
                defaults.put(k.substring("default.".length()), v);
            } else if (k.startsWith("entity.")) {
                String rest = k.substring("entity.".length());
                if (rest.matches("\\d+")) {
                    layer0.put(Integer.parseInt(rest), v);
                } else {
                    entityFields.add(new String[]{rest, v});
                }
            } else if (k.startsWith("blacklist.")) {
                blacklistFields.add(new String[]{k.substring("blacklist.".length()), v});
            } else if (k.startsWith("traits.")) {
                String idx = k.substring("traits.".length());
                if (idx.matches("\\d+")) traitGroups.put(Integer.parseInt(idx), v);
            } else if (k.startsWith("master.")) {
                String rest = k.substring("master.".length());
                if (rest.matches("\\d+")) {
                    masterGroups.put(Integer.parseInt(rest), v);
                } else if (rest.equals("spawnInterval")) {
                    masterInterval = parseInt(v, 40);
                } else if (rest.equals("maxTotalCount")) {
                    masterMax = parseInt(v, 100);
                }
            } else if (k.equals("level.whitelist")) {
                levelWhitelist = splitCsv(v);
            } else if (k.equals("level.blacklist")) {
                levelBlacklist = splitCsv(v);
            }
        }

        LinkedHashSet<String> entityIds = new LinkedHashSet<>(layer0.values());
        for (String ns : mods) {
            int before = entityIds.size();
            collectModEntities(ns, entityIds);
            LOGGER.info("模组 {} 自动导入生物实体 {} 个", ns, entityIds.size() - before);
        }
        entityIds.removeIf(id -> !id.contains(":"));

        Map<String, EntityCfg> configs = new LinkedHashMap<>();
        for (String id : entityIds) {
            EntityCfg cfg = new EntityCfg(id);
            applyDefaults(cfg, defaults);
            configs.put(id, cfg);
        }

        for (String[] entry : entityFields) {
            applyEntityField(entry[0], entry[1], configs);
        }
        for (String[] entry : blacklistFields) {
            EntityCfg cfg = configs.computeIfAbsent(fullId(entry[0]), k -> {
                EntityCfg c = new EntityCfg(k);
                applyDefaults(c, defaults);
                return c;
            });
            cfg.blacklist.addAll(splitCsv(entry[1]));
        }

        for (String spec : traitGroups.values()) {
            applyTraitGroup(spec, entityIds, configs, defaults);
        }
        for (String spec : masterGroups.values()) {
            applyMasterGroup(spec, entityIds, configs, defaults, masterInterval, masterMax);
        }
        for (String spec : curioGroups.values()) {
            applyCurioGroup(spec, configs, defaults);
        }

        List<String> slots = new ArrayList<>(slotBase.isEmpty() ? allCuriosSlots() : slotBase);
        for (String s : slotAdd) {
            if (!slots.contains(s)) slots.add(s);
        }
        slots.removeAll(slotRemove);

        List<String> ordered = new ArrayList<>();
        for (EntityCfg cfg : configs.values()) {
            ordered.add(cfg.id);
        }

        LOGGER.info("莱特兰恶意覆盖: 实体 {} 个, Curios 栏位 {} 个, 白名单 {} 个, 黑名单 {} 个",
                ordered.size(), slots.size(), levelWhitelist.size(), levelBlacklist.size());

        return new HostilityConfigData(ordered, configs, slots, levelWhitelist, levelBlacklist);
    }

    private static void applyDefaults(EntityCfg cfg, Map<String, String> defaults) {
        for (var e : defaults.entrySet()) {
            applyField(cfg, e.getKey(), e.getValue());
        }
    }

    private static void applyEntityField(String rest, String v, Map<String, EntityCfg> configs) {
        String[] parts = rest.split("\\.", 3);
        if (parts.length != 3) return;
        String id = parts[0] + ":" + parts[1];
        EntityCfg cfg = configs.computeIfAbsent(id, EntityCfg::new);
        applyField(cfg, parts[2], v);
    }

    private static void applyField(EntityCfg cfg, String field, String v) {
        try {
            switch (field) {
                case "base" -> cfg.base = Integer.parseInt(v);
                case "min" -> cfg.min = Integer.parseInt(v);
                case "scale" -> cfg.scale = Double.parseDouble(v);
                case "variation" -> cfg.variation = Double.parseDouble(v);
                case "healthScale" -> cfg.healthScale = Double.parseDouble(v);
                case "attackScale" -> cfg.attackScale = Double.parseDouble(v);
                case "apply_chance" -> cfg.applyChance = Double.parseDouble(v);
                case "trait_chance" -> cfg.traitChance = Double.parseDouble(v);
                case "suppression" -> cfg.suppression = Double.parseDouble(v);
                case "minSpawnLevel" -> cfg.minSpawnLevel = Integer.parseInt(v);
                case "maxLevel" -> cfg.maxLevel = Integer.parseInt(v);
                case "maxTraitCount" -> cfg.maxTraitCount = Integer.parseInt(v);
                case "presetTraitsOnly" -> cfg.presetTraitsOnly = parseBool(v);
                default -> LOGGER.debug("忽略未知难度字段: {}", field);
            }
        } catch (NumberFormatException ex) {
            LOGGER.warn("莱特兰恶意配置数值无效: {}={}", field, v);
        }
    }

    private static void applyTraitGroup(String spec, Set<String> entityIds,
                                        Map<String, EntityCfg> configs, Map<String, String> defaults) {
        String[] halves = spec.split("\\|", 2);
        String filter = halves.length == 2 ? halves[0] : "*";
        String body = halves.length == 2 ? halves[1] : halves[0];
        List<String> targets = resolveTargets(filter, entityIds);
        List<TraitEntry> entries = new ArrayList<>();
        List<String> banned = new ArrayList<>();
        parseTraits(body, entries, banned);
        for (String id : targets) {
            EntityCfg cfg = configs.computeIfAbsent(id, k -> {
                EntityCfg c = new EntityCfg(k);
                applyDefaults(c, defaults);
                return c;
            });
            cfg.traits.addAll(entries);
            for (String b : banned) {
                if (!cfg.blacklist.contains(b)) cfg.blacklist.add(b);
            }
        }
    }

    /**
     * 解析 {@code trait:free/min[/1][;cap][;cond=lv/chance[/id]]}。
     * 第三个数字为 1 表示禁止该词条；cap 表示授予后移出随机池；cond 为词条条件。
     */
    private static void parseTraits(String spec, List<TraitEntry> entries, List<String> banned) {
        for (String raw : spec.split(",")) {
            String item = raw.trim();
            if (item.isEmpty()) continue;
            int free = 0;
            int min = 0;
            boolean black = false;
            boolean cap = false;
            Integer condLv = null;
            Float condChance = null;
            String condId = null;
            String[] flags = item.split(";");
            item = flags[0].trim();
            for (int i = 1; i < flags.length; i++) {
                String flag = flags[i].trim();
                if (flag.equals("cap")) {
                    cap = true;
                } else if (flag.startsWith("cond=")) {
                    String[] c = flag.substring("cond=".length()).split("/", 3);
                    if (c.length > 0 && !c[0].isBlank()) condLv = parseInt(c[0].trim(), 0);
                    if (c.length > 1 && !c[1].isBlank()) condChance = (float) parseDouble(c[1].trim(), 1.0);
                    if (c.length > 2 && !c[2].isBlank()) condId = c[2].trim();
                }
            }
            String id = item;
            int lastColon = item.lastIndexOf(':');
            if (lastColon > 0) {
                String tail = item.substring(lastColon + 1);
                if (tail.matches("\\d*/\\d*(/[01])?")) {
                    String[] parts = tail.split("/");
                    free = parseInt(parts[0], 0);
                    min = parts.length > 1 ? parseInt(parts[1], 0) : 0;
                    black = parts.length > 2 && "1".equals(parts[2]);
                    id = item.substring(0, lastColon);
                }
            }
            if (!id.contains(":")) {
                id = DEFAULT_TRAIT_NS + id;
            }
            if (black) {
                banned.add(id);
            } else {
                entries.add(new TraitEntry(id, free, min, cap, condLv, condChance, condId));
            }
        }
    }

    private static void applyMasterGroup(String spec, Set<String> entityIds,
                                         Map<String, EntityCfg> configs, Map<String, String> defaults,
                                         int interval, int maxTotal) {
        String[] halves = spec.split("\\|", 2);
        if (halves.length != 2) {
            LOGGER.warn("领主配置格式错误: {}", spec);
            return;
        }
        List<String> targets = resolveTargets(halves[0], entityIds);
        List<MinionSpec> minions = new ArrayList<>();
        for (String raw : halves[1].split(",")) {
            String item = raw.trim();
            if (item.isEmpty()) continue;
            minions.add(parseMinion(item));
        }
        MasterSpec master = new MasterSpec(interval, maxTotal, minions);
        for (String id : targets) {
            EntityCfg cfg = configs.computeIfAbsent(id, k -> {
                EntityCfg c = new EntityCfg(k);
                applyDefaults(c, defaults);
                return c;
            });
            cfg.master = master;
        }
    }

    /** 解析 {@code entity|slot|item@附魔1/附魔2,...} 形式的饰品配置 */
    private static void applyCurioGroup(String spec, Map<String, EntityCfg> configs,
                                        Map<String, String> defaults) {
        String[] parts = spec.split("\\|", 3);
        if (parts.length < 3) {
            LOGGER.warn("饰品配置格式错误: {}", spec);
            return;
        }
        String id = fullId(parts[0].trim());
        String slot = parts[1].trim();
        if (slot.isEmpty()) return;
        if (!slot.contains("/")) {
            slot = "curios/" + slot;
        }
        EntityCfg cfg = configs.computeIfAbsent(id, k -> {
            EntityCfg c = new EntityCfg(k);
            applyDefaults(c, defaults);
            return c;
        });
        // 若同一实体同一栏位分散在多行，接续已有的槽位序号
        int base = 0;
        if (slot.startsWith("curios/")) {
            for (ItemPoolSpec p : cfg.items) {
                if (p.slot().equals(slot) || p.slot().startsWith(slot + "/")) base++;
            }
        }
        int next = base;
        for (String raw : parts[2].split(",")) {
            String text = raw.trim();
            if (text.isEmpty()) continue;
            String[] seg = text.split("@", 5);
            String item = seg[0].trim();
            List<String> enchants = new ArrayList<>();
            if (seg.length > 1) {
                for (String ench : seg[1].trim().split("/")) {
                    String e = ench.trim();
                    if (!e.isEmpty()) enchants.add(e);
                }
            }
            double chance = 1.0;
            if (seg.length > 2 && !seg[2].isBlank()) {
                try {
                    chance = Double.parseDouble(seg[2].trim());
                } catch (NumberFormatException ex) {
                    LOGGER.warn("饰品概率无效: {}", text);
                }
            }
            int level = 1;
            if (seg.length > 3 && !seg[3].isBlank()) {
                try {
                    level = Integer.parseInt(seg[3].trim());
                } catch (NumberFormatException ex) {
                    LOGGER.warn("饰品等级无效: {}", text);
                }
            }
            int weight = 100;
            if (seg.length > 4 && !seg[4].isBlank()) {
                try {
                    weight = Integer.parseInt(seg[4].trim());
                } catch (NumberFormatException ex) {
                    LOGGER.warn("饰品权重无效: {}", text);
                }
            }
            if (item.isEmpty()) continue;
            // Curios 栏位需要显式指定槽位序号，否则同一个栏位的多件饰品会全部写入 0 号格互相覆盖
            String poolSlot = slot;
            if (slot.startsWith("curios/") && next > 0) {
                poolSlot = slot + "/" + next;
            }
            next++;
            cfg.items.add(new ItemPoolSpec(poolSlot, new ItemEntrySpec(item, enchants, chance, level, weight)));
        }
    }

    private static MinionSpec parseMinion(String item) {
        String type;
        String[] params = new String[0];
        int firstColon = item.indexOf(':');
        int lastColon = item.lastIndexOf(':');
        if (firstColon < 0) {
            type = item;
        } else if (firstColon == lastColon) {
            String tail = item.substring(lastColon + 1);
            if (tail.matches("\\d+.*") && tail.contains("/")) {
                type = item.substring(0, lastColon);
                params = tail.split("/");
            } else {
                type = item;
            }
        } else {
            type = item.substring(0, lastColon);
            params = item.substring(lastColon + 1).split("/");
        }

        int cooldown = 1200;
        int maxCount = 10;
        int spawnRange = 20;
        double linkDistance = 40.0;
        int minLevel = 0;
        double maxHealthPercentage = 20.0;
        boolean copyLevel = true;
        boolean copyTrait = false;
        boolean protectMaster = true;
        boolean discardOnUnlink = true;

        if (params.length >= 1) cooldown = parseInt(params[0], cooldown);
        if (params.length >= 2) maxCount = parseInt(params[1], maxCount);
        if (params.length >= 3) spawnRange = parseInt(params[2], spawnRange);
        if (params.length >= 4) linkDistance = parseDouble(params[3], linkDistance);
        if (params.length >= 5) minLevel = parseInt(params[4], minLevel);
        if (params.length >= 6) maxHealthPercentage = parseDouble(params[5], maxHealthPercentage);
        if (params.length >= 7) copyLevel = Boolean.parseBoolean(params[6]);
        if (params.length >= 8) copyTrait = Boolean.parseBoolean(params[7]);
        if (params.length >= 9) protectMaster = Boolean.parseBoolean(params[8]);
        if (params.length >= 10) discardOnUnlink = Boolean.parseBoolean(params[9]);

        return new MinionSpec(type, cooldown, maxCount, spawnRange, linkDistance, minLevel,
                maxHealthPercentage, copyLevel, copyTrait, protectMaster, discardOnUnlink);
    }

    private static List<String> resolveTargets(String filter, Set<String> entityIds) {
        String f = filter.trim();
        if (f.isEmpty() || f.equals("*") || f.equals("all")) {
            return new ArrayList<>(entityIds);
        }
        List<String> out = new ArrayList<>();
        for (String part : f.split("&")) {
            String id = part.trim();
            if (id.isEmpty()) continue;
            if (id.equals("*")) {
                out.addAll(entityIds);
            } else {
                out.add(id);
            }
        }
        return out;
    }

    private static String fullId(String rest) {
        String[] parts = rest.split("\\.", 2);
        return parts.length == 2 ? parts[0] + ":" + parts[1] : rest;
    }

    private static void collectModEntities(String ns, Set<String> out) {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (key == null || !key.getNamespace().equals(ns)) continue;
            if (type.getCategory() == MobCategory.MISC) continue;
            out.add(key.toString());
        }
    }

    private static List<String> allCuriosSlots() {
        java.util.TreeSet<String> names = new java.util.TreeSet<>();

        Path modsDir = FMLPaths.MODSDIR.get();
        if (Files.isDirectory(modsDir)) {
            try (var stream = Files.list(modsDir)) {
                for (Path p : stream.toList()) {
                    String fn = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    if (fn.endsWith(".jar")) {
                        collectSlotsFromJar(p, names);
                    } else if (Files.isDirectory(p)) {
                        collectSlotsFromDir(p, names);
                    }
                }
            } catch (IOException e) {
                LOGGER.warn("扫描模组目录 Curios 栏位失败: {}", e.toString());
            }
        }

        Path kubejs = FMLPaths.GAMEDIR.get().resolve("kubejs").resolve("data");
        if (Files.isDirectory(kubejs)) {
            collectSlotsFromDir(kubejs, names);
        }

        if (names.isEmpty()) {
            try {
                names.addAll(CuriosApi.getSlots().keySet());
            } catch (Throwable t) {
                LOGGER.warn("读取 Curios 栏位失败: {}", t.toString());
            }
        }

        LOGGER.info("自动读取 Curios 栏位 {} 个: {}", names.size(), names);
        return new ArrayList<>(names);
    }

    private static void collectSlotsFromJar(Path jar, Set<String> names) {
        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                String slot = slotNameFromPath(entries.nextElement().getName());
                if (slot != null) names.add(slot);
            }
        } catch (IOException ignored) {
        }
    }

    private static void collectSlotsFromDir(Path root, Set<String> names) {
        try (var stream = Files.walk(root, 8)) {
            for (Path p : stream.toList()) {
                if (!Files.isRegularFile(p)) continue;
                Path rel = root.relativize(p);
                StringBuilder sb = new StringBuilder();
                for (Path part : rel) {
                    if (!sb.isEmpty()) sb.append('/');
                    sb.append(part);
                }
                String slot = slotNameFromPath(sb.toString());
                if (slot != null) names.add(slot);
            }
        } catch (IOException ignored) {
        }
    }

    private static String slotNameFromPath(String path) {
        if (!path.startsWith("data/") || !path.endsWith(".json")) return null;
        int idx = path.indexOf("/curios/slots/");
        if (idx < 0) return null;
        String rest = path.substring(idx + "/curios/slots/".length());
        if (rest.isEmpty() || rest.indexOf('/') >= 0) return null;
        return rest.substring(0, rest.length() - ".json".length());
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static double parseDouble(String s, double def) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static boolean parseBool(String s) {
        String v = s.trim();
        return v.equalsIgnoreCase("true") || v.equals("1") || v.equalsIgnoreCase("yes");
    }

    private static List<String> splitCsv(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String p : s.split(",")) {
            String t = p.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    // ==================== 数据包生成 ====================

    private static void generatePack(Path root, HostilityConfigData data) throws IOException {
        deleteRecursively(root.resolve("data"));
        Files.createDirectories(root);
        Files.writeString(root.resolve("pack.mcmeta"),
                "{\"pack\":{\"pack_format\":" + PACK_FORMAT
                        + ",\"description\":\"莱特兰恶意覆盖 & Curios 栏位\"}}",
                StandardCharsets.UTF_8);

        Map<String, List<String>> curiosByNs = new LinkedHashMap<>();
        for (String id : data.entities()) {
            int colon = id.indexOf(':');
            if (colon <= 0) continue;
            curiosByNs.computeIfAbsent(id.substring(0, colon), k -> new ArrayList<>()).add(id);
        }
        for (var entry : curiosByNs.entrySet()) {
            String ns = entry.getKey();
            Path dir = root.resolve("data").resolve(ns).resolve("curios").resolve("entities");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("l2hostility_" + ns + ".json"),
                    curiosJson(entry.getValue(), data.curiosSlots()), StandardCharsets.UTF_8);
        }

        // 实体配置写在实体自身的命名空间下：l2library 会丢弃「命名空间不是已加载模组」的配置；
        // 同时把生成的文件键记录下来，交给 EntityConfigOverrideMixin 在合并末尾重新追加，
        // 保证覆盖一定生效（l2library 的合并顺序取决于 HashMap 迭代顺序，单靠文件本身会输给内置配置）。
        List<ResourceLocation> keys = new ArrayList<>();
        for (EntityCfg cfg : data.configs().values()) {
            String ns = cfg.id.substring(0, cfg.id.indexOf(':'));
            String name = cfg.id.substring(cfg.id.indexOf(':') + 1);
            Path dir = root.resolve("data").resolve(ns)
                    .resolve("l2hostility_config").resolve("entity");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(name + ".json"),
                    entityJson(cfg), StandardCharsets.UTF_8);
            keys.add(new ResourceLocation(ns, "entity/" + name));
        }
        overrideKeys = List.copyOf(keys);

        writeEntityTag(root, "whitelist", data.levelWhitelist());
        writeEntityTag(root, "blacklist", data.levelBlacklist());
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var stream = Files.walk(dir)) {
            List<Path> paths = stream.sorted(Comparator.reverseOrder()).toList();
            for (Path p : paths) {
                Files.deleteIfExists(p);
            }
        }
    }

    private static void writeEntityTag(Path root, String name, List<String> values) throws IOException {
        if (values.isEmpty()) return;
        Path dir = root.resolve("data").resolve("l2hostility")
                .resolve("tags").resolve("entity_types");
        Files.createDirectories(dir);
        // required=false：引用未安装模组的实体时，标签不会被整份丢弃
        StringBuilder sb = new StringBuilder("{\n  \"replace\": false,\n  \"values\": [\n");
        for (int i = 0; i < values.size(); i++) {
            sb.append("    {\"id\": \"").append(values.get(i)).append("\", \"required\": false}");
            if (i < values.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("  ]\n}\n");
        Files.writeString(dir.resolve(name + ".json"), sb.toString(), StandardCharsets.UTF_8);
    }

    // ==================== JSON 生成 ====================

    private static String curiosJson(List<String> entities, List<String> slots) {
        return "{\n  \"conditions\": [],\n  \"entities\": " + strArray(entities, "    ")
                + ",\n  \"slots\": " + strArray(slots, "    ") + "\n}\n";
    }

    private static String entityJson(EntityCfg c) {
        // 字段与莱特兰内置配置保持一致（全部显式写出），避免 l2serial 对缺失字段的反序列化差异
        List<String> fields = new ArrayList<>();
        fields.add("\"entities\": " + strArray(List.of(c.id), "    "));
        fields.add("\"difficulty\": " + difficultyJson(c));
        fields.add("\"healthScale\": " + num(c.healthScale != null ? c.healthScale : 1.0));
        fields.add("\"attackScale\": " + num(c.attackScale != null ? c.attackScale : 1.0));
        fields.add("\"minSpawnLevel\": " + (c.minSpawnLevel != null ? c.minSpawnLevel : 0));
        fields.add("\"maxLevel\": " + (c.maxLevel != null ? c.maxLevel : 0));
        fields.add("\"maxTraitCount\": " + (c.maxTraitCount != null ? c.maxTraitCount : -1));
        fields.add("\"presetTraitsOnly\": " + (c.presetTraitsOnly != null && c.presetTraitsOnly));
        fields.add("\"blacklist\": " + strArray(c.blacklist, "    "));
        fields.add("\"traits\": " + traitsJson(c.traits));
        fields.add("\"items\": " + itemsJson(c.items));
        fields.add("\"specialConditions\": []");
        if (c.master != null) fields.add("\"asMaster\": " + masterJson(c.master));

        return "{\n  \"list\": [{\n    " + String.join(",\n    ", fields) + "\n  }]\n}\n";
    }

    private static String difficultyJson(EntityCfg c) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("apply_chance", num(c.applyChance != null ? c.applyChance : 1.0));
        f.put("base", String.valueOf(c.base != null ? c.base : 0));
        f.put("min", String.valueOf(c.min != null ? c.min : 0));
        f.put("scale", num(c.scale != null ? c.scale : 0.0));
        f.put("suppression", num(c.suppression != null ? c.suppression : 0.0));
        f.put("trait_chance", num(c.traitChance != null ? c.traitChance : 1.0));
        f.put("variation", num(c.variation != null ? c.variation : 0.0));
        return obj(f, "    ");
    }

    private static String traitsJson(List<TraitEntry> traits) {
        List<String> items = new ArrayList<>();
        for (TraitEntry t : traits) {
            Map<String, String> f = new LinkedHashMap<>();
            f.put("cap", t.cap() ? "true" : "false");
            if (t.condLv() != null || t.condChance() != null || t.condId() != null) {
                Map<String, String> cond = new LinkedHashMap<>();
                cond.put("chance", num(t.condChance() != null ? t.condChance() : 1.0f));
                if (t.condId() != null) cond.put("id", "\"" + t.condId() + "\"");
                cond.put("lv", String.valueOf(t.condLv() != null ? t.condLv() : 0));
                f.put("condition", obj(cond, "        "));
            }
            f.put("free", String.valueOf(t.free()));
            f.put("min", String.valueOf(t.min()));
            f.put("trait", "\"" + t.id() + "\"");
            items.add(obj(f, "      "));
        }
        return arr(items, "    ");
    }

    private static String itemsJson(List<ItemPoolSpec> pools) {
        List<String> items = new ArrayList<>();
        for (ItemPoolSpec p : pools) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("stack", stackJson(p.entry()));
            entry.put("weight", Integer.toString(p.entry().weight()));
            Map<String, String> pool = new LinkedHashMap<>();
            pool.put("chance", num(p.entry().chance()));
            pool.put("entries", arr(List.of(obj(entry, "          ")), "        "));
            pool.put("level", Integer.toString(p.entry().level()));
            pool.put("slot", "\"" + p.slot() + "\"");
            items.add(obj(pool, "      "));
        }
        return arr(items, "    ");
    }

    private static String stackJson(ItemEntrySpec e) {
        Map<String, String> stack = new LinkedHashMap<>();
        if (!e.enchants().isEmpty()) {
            // 1.20.1 使用 item + nbt 的写法，附魔写入 NBT 的 Enchantments 列表
            StringBuilder nbt = new StringBuilder("{Enchantments:[");
            for (int i = 0; i < e.enchants().size(); i++) {
                if (i > 0) nbt.append(",");
                nbt.append("{id:\"").append(e.enchants().get(i)).append("\",lvl:1s}");
            }
            nbt.append("]}");
            String escaped = nbt.toString().replace("\\", "\\\\").replace("\"", "\\\"");
            stack.put("nbt", "\"" + escaped + "\"");
        }
        stack.put("item", "\"" + e.item() + "\"");
        return obj(stack, "          ");
    }

    private static String masterJson(MasterSpec m) {
        List<String> minions = new ArrayList<>();
        for (MinionSpec s : m.minions()) {
            Map<String, String> f = new LinkedHashMap<>();
            f.put("type", "\"" + s.type() + "\"");
            f.put("cooldown", String.valueOf(s.cooldown()));
            f.put("maxCount", String.valueOf(s.maxCount()));
            f.put("spawnRange", String.valueOf(s.spawnRange()));
            f.put("linkDistance", num(s.linkDistance()));
            f.put("minLevel", String.valueOf(s.minLevel()));
            f.put("maxHealthPercentage", num(s.maxHealthPercentage()));
            f.put("copyLevel", String.valueOf(s.copyLevel()));
            f.put("copyTrait", String.valueOf(s.copyTrait()));
            f.put("protectMaster", String.valueOf(s.protectMaster()));
            f.put("discardOnUnlink", String.valueOf(s.discardOnUnlink()));
            minions.add(obj(f, "        "));
        }
        Map<String, String> f = new LinkedHashMap<>();
        f.put("spawnInterval", String.valueOf(m.spawnInterval()));
        f.put("maxTotalCount", String.valueOf(m.maxTotalCount()));
        f.put("minions", arr(minions, "      "));
        return obj(f, "    ");
    }

    private static String obj(Map<String, String> fields, String indent) {
        StringBuilder sb = new StringBuilder("{\n");
        int i = 0;
        for (var e : fields.entrySet()) {
            sb.append(indent).append("  \"").append(e.getKey()).append("\": ").append(e.getValue());
            if (++i < fields.size()) sb.append(",");
            sb.append("\n");
        }
        return sb.append(indent).append("}").toString();
    }

    private static String arr(List<String> items, String indent) {
        if (items.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < items.size(); i++) {
            sb.append(indent).append("  ").append(items.get(i));
            if (i < items.size() - 1) sb.append(",");
            sb.append("\n");
        }
        return sb.append(indent).append("]").toString();
    }

    private static String strArray(List<String> values, String indent) {
        List<String> quoted = new ArrayList<>();
        for (String v : values) {
            quoted.add("\"" + v + "\"");
        }
        return arr(quoted, indent);
    }

    private static String num(double d) {
        if (d == Math.rint(d) && !Double.isInfinite(d)) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    // ==================== 默认配置文件 ====================

    private static void writeDefaultConfig(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("""
                    # ==============================================================
                    # 莱特兰恶意等级 / Curios 实体栏位 / 生效名单 覆盖配置
                    # L2Hostility level & Curios slot overrides
                    # 修改后重启游戏生效 / Restart the game to apply changes
                    # ==============================================================

                    # ===== 第 0 层：实体清单 =====
                    # Layer 0: explicit entity list (namespace:name)
                    # 这里列出的实体会自动注册 Curios 栏位并生成恶意等级配置
                    entity.1=minecraft:wither
                    entity.2=minecraft:warden
                    entity.3=cataclysm:ancient_remnant

                    # ===== 第 1 层：按模组批量导入 =====
                    # Layer 1: import every mob of these mod namespaces
                    # 填写模组命名空间，会自动把该模组所有生物实体加入第 0 层
                    mods=cataclysm,caerula_arbor

                    # ===== Curios 栏位 =====
                    # 留空 = 自动读取整合包内全部栏位
                    # empty = auto-detect every registered Curios slot
                    curios.slots=
                    curios.slots.add=
                    curios.slots.remove=

                    # ===== 第 2 层：默认难度 =====
                    # Layer 2: default difficulty for every layer-0 entity
                    default.base=30
                    default.min=200
                    default.scale=0
                    default.variation=0
                    default.healthScale=1
                    default.attackScale=1
                    # apply_chance 难度生效概率乘数，trait_chance 词条生成概率乘数，suppression 抑制系数
                    default.apply_chance=1
                    default.trait_chance=1
                    default.suppression=0

                    # 单实体覆盖 / per-entity override
                    # entity.<命名空间>.<实体>.<字段>=数值
                    # 可用字段：base/min/scale/variation/healthScale/attackScale/
                    #          apply_chance/trait_chance/suppression/
                    #          minSpawnLevel（生成最低等级）/maxLevel（生成最高等级）/
                    #          maxTraitCount（词条数量上限，-1 不限）/presetTraitsOnly（1 = 只用预设词条）
                    # healthScale / attackScale 缩放的是「莱特兰按恶意等级提供的加成」，不是总血量/总攻击
                    # 最终生命 = 原版生命 ×（1 + 等级生命加成 × healthScale）
                    # 1 = 加成不变；2 = 加成翻倍；0 = 无等级加成
                    entity.minecraft.wither.base=30
                    entity.minecraft.wither.min=800
                    entity.minecraft.wither.scale=0
                    entity.minecraft.wither.healthScale=0.8
                    entity.minecraft.wither.attackScale=0.12

                    # ===== 第 3 层：特质 =====
                    # Layer 3: traits
                    # 格式 format: traits.<序号>=<实体过滤>|<特质>:<free>/<min>[/1][;cap][;cond=<lv>/<chance>[/<进度ID>]],...
                    # 末尾 /1 表示禁止该词条获得
                    # ;cap 表示授予后从随机池移除（不再随机获得该词条）
                    # ;cond= 词条生效条件：最低怪物等级 / 概率 / 需要的进度 ID
                    # 过滤填 * 表示第 0 层全部实体，多个实体用 & 分隔
                    # filter * = all layer-0 entities, & separates several ids
                    # l2hostility: 前缀可省略 / the l2hostility: prefix is optional
                    traits.1=*|tank:3/5,killer_aura:2/2
                    traits.2=cataclysm:ancient_remnant|master:1/0,curseofpandora:reality:4/4;cap;cond=50/0.5

                    # ===== 第 4 层：领主随从 =====
                    # Layer 4: master / minions
                    # 格式 format: master.<序号>=<实体>|<随从>:<cooldown>/<maxCount>/<spawnRange>/<linkDistance>/<minLevel>/<maxHealthPercentage>/<copyLevel>/<copyTrait>/<protectMaster>/<discardOnUnlink>
                    master.spawnInterval=40
                    master.maxTotalCount=100
                    master.1=cataclysm:ancient_remnant|cataclysm:wadjet,cataclysm:kobolediator

                    # ===== 第 5 层：装备 & 饰品 =====
                    # Layer 5: equipment & curios items
                    # 栏位 slot: equipment/mainhand|offhand|head|chest|legs|feet（主手/副手/头盔/胸甲/护腿/靴子）
                    #            或 curios/<栏位>（如 curios/ring）
                    # 格式 format: curios.<序号>=<实体>|<栏位>|<物品>@<附魔1>/<附魔2>[@chance[@level[@weight]]],...
                    # 每个栏位可写多件物品，生成时每件都会放入该栏位
                    # each item becomes its own pool and is placed into the slot
                    # chance 生成概率（默认 1），level 等级要求（默认 1），weight 池内权重（默认 100）
                    curios.1=cataclysm:ancient_remnant|equipment/mainhand|minecraft:netherite_sword@minecraft:sharpness/minecraft:looting@1@1@100
                    curios.2=cataclysm:ancient_remnant|ring|l2hostility:ring_of_divinity@minecraft:vanishing_curse/l2hostility:vanish@1@1@100

                    # ===== 恶意等级生效名单 =====
                    # Which entities may have a L2Hostility level
                    # 数据包标签默认与莱特兰内置名单合并（叠加，不覆盖）
                    # tag lists are merged with the built-in ones, not replaced
                    level.whitelist=
                    level.blacklist=
                    """);
        }
    }
}
