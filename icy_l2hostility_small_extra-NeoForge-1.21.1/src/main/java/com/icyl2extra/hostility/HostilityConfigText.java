package com.icyl2extra.hostility;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.TreeMap;

public final class HostilityConfigText {

    public final List<String> entities = new ArrayList<>();
    public String mods = "";
    public String curiosSlots = "";
    public String curiosSlotsAdd = "";
    public String curiosSlotsRemove = "";
    /** 第 2 层默认难度：base/min/scale/variation/healthScale/attackScale */
    public final LinkedHashMap<String, String> defaults = new LinkedHashMap<>();
    /** 单实体难度覆盖 */
    public final LinkedHashMap<String, LinkedHashMap<String, String>> overrides = new LinkedHashMap<>();
    /** 第 3 层：实体 -> 词条 -> 设置 */
    public final LinkedHashMap<String, LinkedHashMap<String, TraitSetting>> traits = new LinkedHashMap<>();
    /** 第 4 层：实体 -> 随从列表 */
    public final LinkedHashMap<String, List<MinionCfg>> masters = new LinkedHashMap<>();
    /** 第 5 层：实体 -> 饰品栏位 -> 该栏位内的饰品 */
    public final LinkedHashMap<String, LinkedHashMap<String, List<SlotItem>>> curios = new LinkedHashMap<>();
    public String masterInterval = "40";
    public String masterMax = "100";
    public String levelWhitelist = "";
    public String levelBlacklist = "";

    /** 单条词条设置：free 免费等级、min 最低等级、black 是否禁止、cap 是否授予后移出随机池 */
    public static final class TraitSetting {
        public String free = "";
        public String min = "";
        public boolean black;
        public boolean cap;
        /** 词条条件：最低怪物等级，空 = 不限制 */
        public String condLv = "";
        /** 词条条件：触发概率，空 = 1 */
        public String condChance = "";
        /** 词条条件：需要的进度 ID，空 = 不限制 */
        public String condId = "";

        public boolean isEmpty() {
            return free.isBlank() && min.isBlank() && !black && !cap
                    && condLv.isBlank() && condChance.isBlank() && condId.isBlank();
        }

        public String spec(String traitId) {
            String f = free.isBlank() ? "0" : free.trim();
            String m = min.isBlank() ? "0" : min.trim();
            StringBuilder sb = new StringBuilder(traitId).append(':').append(f).append('/').append(m);
            if (black) sb.append("/1");
            if (cap) sb.append(";cap");
            if (!condLv.isBlank() || !condChance.isBlank() || !condId.isBlank()) {
                sb.append(";cond=")
                        .append(condLv.isBlank() ? "0" : condLv.trim()).append('/')
                        .append(condChance.isBlank() ? "1" : condChance.trim());
                if (!condId.isBlank()) sb.append('/').append(condId.trim());
            }
            return sb.toString();
        }
    }

    /** 单个随从配置 */
    public static final class MinionCfg {
        public String type = "";
        public String cooldown = "1200";
        public String maxCount = "10";
        public String spawnRange = "20";
        public String linkDistance = "40";
        public String minLevel = "0";
        public String maxHealthPercentage = "20";
        public boolean copyLevel = true;
        public boolean copyTrait = false;
        public boolean protectMaster = true;
        public boolean discardOnUnlink = true;

        public String spec() {
            return type + ":" + cooldown + "/" + maxCount + "/" + spawnRange + "/" + linkDistance + "/"
                    + minLevel + "/" + maxHealthPercentage + "/"
                    + copyLevel + "/" + copyTrait + "/" + protectMaster + "/" + discardOnUnlink;
        }

        public static MinionCfg parse(String item) {
            MinionCfg m = new MinionCfg();
            String s = item.trim();
            if (s.isEmpty()) return m;
            String type = s;
            String[] params = new String[0];
            int first = s.indexOf(':');
            int last = s.lastIndexOf(':');
            if (first < 0) {
                m.type = s;
                return m;
            }
            if (first == last) {
                String tail = s.substring(last + 1);
                if (tail.matches("\\d+.*") && tail.contains("/")) {
                    type = s.substring(0, last);
                    params = tail.split("/");
                }
            } else {
                type = s.substring(0, last);
                params = s.substring(last + 1).split("/");
            }
            m.type = type;
            if (params.length >= 1) m.cooldown = params[0];
            if (params.length >= 2) m.maxCount = params[1];
            if (params.length >= 3) m.spawnRange = params[2];
            if (params.length >= 4) m.linkDistance = params[3];
            if (params.length >= 5) m.minLevel = params[4];
            if (params.length >= 6) m.maxHealthPercentage = params[5];
            if (params.length >= 7) m.copyLevel = Boolean.parseBoolean(params[6]);
            if (params.length >= 8) m.copyTrait = Boolean.parseBoolean(params[7]);
            if (params.length >= 9) m.protectMaster = Boolean.parseBoolean(params[8]);
            if (params.length >= 10) m.discardOnUnlink = Boolean.parseBoolean(params[9]);
            return m;
        }
    }

    /** 第 5 层：某个栏位中的一件饰品 */
    public static final class SlotItem {
        public String item = "";
        public String enchants = "minecraft:vanishing_curse,l2hostility:vanish";
        /** 该饰品池的生成概率，默认 1 */
        public String chance = "1";
        /** 该饰品池的等级要求，默认 1 */
        public String level = "1";
        /** 该饰品在池中的权重，默认 100 */
        public String weight = "100";

        public boolean isEmpty() {
            return item.isBlank();
        }
    }

    public HostilityConfigText() {
        defaults.put("base", "30");
        defaults.put("min", "200");
        defaults.put("scale", "0");
        defaults.put("variation", "0");
        defaults.put("healthScale", "1");
        defaults.put("attackScale", "1");
        defaults.put("apply_chance", "1");
        defaults.put("trait_chance", "1");
        defaults.put("suppression", "0");
    }

    public static HostilityConfigText read(Path file) {
        HostilityConfigText doc = new HostilityConfigText();
        if (!Files.exists(file)) return doc;
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException e) {
            return doc;
        }
        return parse(props);
    }

    public static HostilityConfigText parse(Properties props) {
        HostilityConfigText doc = new HostilityConfigText();
        doc.defaults.clear();
        doc.defaults.putAll(new HostilityConfigText().defaults);

        TreeMap<Integer, String> layer0 = new TreeMap<>();
        TreeMap<Integer, String> traitLines = new TreeMap<>();
        TreeMap<Integer, String> masterLines = new TreeMap<>();
        TreeMap<Integer, String> curioLines = new TreeMap<>();

        for (String rawKey : props.stringPropertyNames()) {
            String k = rawKey.trim();
            String v = props.getProperty(rawKey).trim();
            if (k.equals("mods")) {
                doc.mods = v;
            } else if (k.equals("curios.slots")) {
                doc.curiosSlots = v;
            } else if (k.equals("curios.slots.add")) {
                doc.curiosSlotsAdd = v;
            } else if (k.equals("curios.slots.remove")) {
                doc.curiosSlotsRemove = v;
            } else if (k.startsWith("curios.")) {
                String idx = k.substring("curios.".length());
                if (idx.matches("\\d+")) curioLines.put(Integer.parseInt(idx), v);
            } else if (k.startsWith("default.")) {
                String field = k.substring("default.".length());
                if (!field.equals("blacklist")) {
                    doc.defaults.put(field, v);
                }
            } else if (k.startsWith("entity.")) {
                String rest = k.substring("entity.".length());
                if (rest.matches("\\d+")) {
                    layer0.put(Integer.parseInt(rest), v);
                } else {
                    String[] parts = rest.split("\\.", 3);
                    if (parts.length == 3) {
                        doc.overrides
                                .computeIfAbsent(parts[0] + ":" + parts[1], x -> new LinkedHashMap<>())
                                .put(parts[2], v);
                    }
                }
            } else if (k.startsWith("traits.")) {
                String idx = k.substring("traits.".length());
                if (idx.matches("\\d+")) traitLines.put(Integer.parseInt(idx), v);
            } else if (k.startsWith("master.")) {
                String rest = k.substring("master.".length());
                if (rest.matches("\\d+")) {
                    masterLines.put(Integer.parseInt(rest), v);
                } else if (rest.equals("spawnInterval")) {
                    doc.masterInterval = v;
                } else if (rest.equals("maxTotalCount")) {
                    doc.masterMax = v;
                }
            } else if (k.equals("level.whitelist")) {
                doc.levelWhitelist = v;
            } else if (k.equals("level.blacklist")) {
                doc.levelBlacklist = v;
            }
        }

        for (String id : layer0.values()) {
            if (!id.isBlank()) doc.entities.add(id.trim());
        }

        for (String line : traitLines.values()) {
            applyTraitLine(doc, line);
        }
        for (String line : masterLines.values()) {
            applyMasterLine(doc, line);
        }
        for (String line : curioLines.values()) {
            applyCurioLine(doc, line);
        }
        return doc;
    }

    private static void applyTraitLine(HostilityConfigText doc, String line) {
        if (line.isBlank()) return;
        String[] halves = line.split("\\|", 2);
        String filter = halves.length == 2 ? halves[0].trim() : "*";
        String body = halves.length == 2 ? halves[1] : halves[0];
        for (String target : resolveTargets(filter, doc.entities)) {
            LinkedHashMap<String, TraitSetting> map = doc.traits.computeIfAbsent(target, k -> new LinkedHashMap<>());
            for (String raw : body.split(",")) {
                String item = raw.trim();
                if (item.isEmpty()) continue;
                String traitId = item;
                TraitSetting setting = new TraitSetting();
                String[] flags = item.split(";");
                item = flags[0].trim();
                for (int i = 1; i < flags.length; i++) {
                    String flag = flags[i].trim();
                    if (flag.equals("cap")) {
                        setting.cap = true;
                    } else if (flag.startsWith("cond=")) {
                        String[] c = flag.substring("cond=".length()).split("/", 3);
                        setting.condLv = c.length > 0 ? c[0].trim() : "";
                        setting.condChance = c.length > 1 ? c[1].trim() : "";
                        setting.condId = c.length > 2 ? c[2].trim() : "";
                    }
                }
                int lastColon = item.lastIndexOf(':');
                if (lastColon > 0) {
                    String tail = item.substring(lastColon + 1);
                    if (tail.matches("\\d*/\\d*(/[01])?")) {
                        String[] parts = tail.split("/");
                        setting.free = parts.length > 0 ? parts[0] : "";
                        setting.min = parts.length > 1 ? parts[1] : "";
                        setting.black = parts.length > 2 && "1".equals(parts[2]);
                        traitId = item.substring(0, lastColon);
                    }
                }
                if (!traitId.contains(":")) traitId = "l2hostility:" + traitId;
                map.put(traitId, setting);
            }
        }
    }

    private static void applyMasterLine(HostilityConfigText doc, String line) {
        if (line.isBlank()) return;
        String[] halves = line.split("\\|", 2);
        if (halves.length != 2) return;
        List<MinionCfg> minions = new ArrayList<>();
        for (String raw : halves[1].split(",")) {
            String item = raw.trim();
            if (!item.isEmpty()) minions.add(MinionCfg.parse(item));
        }
        if (minions.isEmpty()) return;
        for (String target : resolveTargets(halves[0].trim(), doc.entities)) {
            doc.masters.put(target, new ArrayList<>(minions));
        }
    }

    private static void applyCurioLine(HostilityConfigText doc, String line) {
        if (line.isBlank()) return;
        String[] parts = line.split("\\|", 3);
        if (parts.length < 3) return;
        String entity = parts[0].trim();
        String slot = parts[1].trim();
        if (entity.isEmpty() || slot.isEmpty()) return;
        List<SlotItem> items = new ArrayList<>();
        for (String raw : parts[2].split(",")) {
            String text = raw.trim();
            if (text.isEmpty()) {
                items.add(new SlotItem());
                continue;
            }
            SlotItem si = new SlotItem();
            String[] seg = text.split("@", 5);
            si.item = seg[0].trim();
            if (seg.length > 1 && !seg[1].isBlank()) {
                si.enchants = seg[1].trim();
            }
            if (seg.length > 2 && !seg[2].isBlank()) {
                si.chance = seg[2].trim();
            }
            if (seg.length > 3 && !seg[3].isBlank()) {
                si.level = seg[3].trim();
            }
            if (seg.length > 4 && !seg[4].isBlank()) {
                si.weight = seg[4].trim();
            }
            items.add(si);
        }
        doc.curios.computeIfAbsent(entity, k -> new LinkedHashMap<>()).put(slot, items);
    }

    private static List<String> resolveTargets(String filter, List<String> entities) {
        String f = filter.trim();
        List<String> out = new ArrayList<>();
        if (f.isEmpty() || f.equals("*") || f.equals("all")) {
            out.addAll(entities);
            return out;
        }
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String part : f.split("&")) {
            String id = part.trim();
            if (id.isEmpty()) continue;
            if (id.equals("*")) {
                set.addAll(entities);
            } else {
                set.add(id);
            }
        }
        out.addAll(set);
        return out;
    }

    public String toFileText() {
        StringBuilder sb = new StringBuilder();
        sb.append("# ==============================================================\n");
        sb.append("# 莱特兰恶意等级 / Curios 实体栏位 / 生效名单 覆盖配置\n");
        sb.append("# L2Hostility level & Curios slot overrides\n");
        sb.append("# 由游戏内可视化界面生成 / Generated by the in-game editor\n");
        sb.append("# ==============================================================\n\n");

        sb.append("# ===== 第 0 层：实体清单 / Layer 0: entity list =====\n");
        int i = 1;
        for (String id : entities) {
            if (id.isBlank()) continue;
            sb.append("entity.").append(i++).append('=').append(id.trim()).append('\n');
        }
        sb.append('\n');

        sb.append("# ===== 第 1 层：按模组批量导入 / Layer 1: import whole mods =====\n");
        sb.append("mods=").append(mods).append("\n\n");

        sb.append("# ===== Curios 栏位 / slots（留空自动读取全部）=====\n");
        sb.append("curios.slots=").append(curiosSlots).append('\n');
        sb.append("curios.slots.add=").append(curiosSlotsAdd).append('\n');
        sb.append("curios.slots.remove=").append(curiosSlotsRemove).append("\n\n");

        sb.append("# ===== 第 2 层：默认难度 / Layer 2: default difficulty =====\n");
        for (var e : defaults.entrySet()) {
            sb.append("default.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        sb.append('\n');

        if (!overrides.isEmpty()) {
            sb.append("# 单实体覆盖 / per-entity override\n");
            for (var entry : overrides.entrySet()) {
                String id = entry.getKey();
                int colon = id.indexOf(':');
                if (colon <= 0) continue;
                String keyPrefix = "entity." + id.substring(0, colon) + "." + id.substring(colon + 1) + ".";
                for (var f : entry.getValue().entrySet()) {
                    sb.append(keyPrefix).append(f.getKey()).append('=').append(f.getValue()).append('\n');
                }
            }
            sb.append('\n');
        }

        sb.append("# ===== 第 3 层：特质 / Layer 3: traits =====\n");
        sb.append("# 格式 entity|trait:free/min[/1]，/1 表示禁止该词条\n");
        i = 1;
        for (var entry : traits.entrySet()) {
            StringBuilder line = new StringBuilder();
            for (var t : entry.getValue().entrySet()) {
                if (t.getValue().isEmpty()) continue;
                if (line.length() > 0) line.append(',');
                line.append(t.getValue().spec(t.getKey()));
            }
            if (line.length() == 0) continue;
            sb.append("traits.").append(i++).append('=').append(entry.getKey()).append('|').append(line).append('\n');
        }
        sb.append('\n');

        sb.append("# ===== 第 4 层：领主随从 / Layer 4: master =====\n");
        sb.append("# 格式 entity|type:cooldown/maxCount/spawnRange/linkDistance/minLevel/maxHealth%/copyLevel/copyTrait/protectMaster/discardOnUnlink\n");
        sb.append("master.spawnInterval=").append(masterInterval).append('\n');
        sb.append("master.maxTotalCount=").append(masterMax).append('\n');
        i = 1;
        for (var entry : masters.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            StringBuilder line = new StringBuilder();
            for (MinionCfg m : entry.getValue()) {
                if (m.type.isBlank()) continue;
                if (line.length() > 0) line.append(',');
                line.append(m.spec());
            }
            if (line.length() == 0) continue;
            sb.append("master.").append(i++).append('=').append(entry.getKey()).append('|').append(line).append('\n');
        }
        sb.append('\n');

        sb.append("# ===== 第 5 层：饰品 / Layer 5: curios items =====\n");
        sb.append("# slot 可填 curios/<栏位> 或装备栏 equipment/mainhand|offhand|head|chest|legs|feet\n");
        sb.append("# 格式 entity|slot|item@附魔1/附魔2[@chance[@level[@weight]]],...\n");
        sb.append("# chance / level / weight 省略时默认为 1 / 1 / 100\n");
        i = 1;
        for (var entry : curios.entrySet()) {
            for (var slotEntry : entry.getValue().entrySet()) {
                StringBuilder line = new StringBuilder();
                for (SlotItem si : slotEntry.getValue()) {
                    if (si.isEmpty()) continue;
                    if (line.length() > 0) line.append(',');
                    line.append(si.item.trim());
                    String ench = si.enchants.isBlank() ? "" : si.enchants.trim().replace(',', '/');
                    boolean chanceDefault = si.chance.isBlank() || "1".equals(si.chance.trim());
                    boolean levelDefault = si.level.isBlank() || "1".equals(si.level.trim());
                    boolean weightDefault = si.weight.isBlank() || "100".equals(si.weight.trim());
                    boolean anyExtra = !chanceDefault || !levelDefault || !weightDefault;
                    if (!ench.isEmpty() || anyExtra) {
                        line.append('@').append(ench);
                    }
                    if (anyExtra) {
                        line.append('@').append(chanceDefault ? "1" : si.chance.trim());
                    }
                    if (!levelDefault || !weightDefault) {
                        line.append('@').append(levelDefault ? "1" : si.level.trim());
                    }
                    if (!weightDefault) {
                        line.append('@').append(si.weight.trim());
                    }
                }
                if (line.length() == 0) continue;
                sb.append("curios.").append(i++).append('=')
                        .append(entry.getKey()).append('|')
                        .append(slotEntry.getKey()).append('|')
                        .append(line).append('\n');
            }
        }
        sb.append('\n');

        sb.append("# ===== 恶意等级生效名单 / level whitelist & blacklist =====\n");
        sb.append("# 数据包标签默认与莱特兰内置名单合并（叠加，不覆盖）\n");
        sb.append("level.whitelist=").append(levelWhitelist).append('\n');
        sb.append("level.blacklist=").append(levelBlacklist).append('\n');
        return sb.toString();
    }
}
