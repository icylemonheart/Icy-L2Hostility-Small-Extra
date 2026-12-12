package com.icyl2extra.client;

import com.icyl2extra.hostility.HostilityConfigText;
import com.icyl2extra.hostility.HostilityConfigText.MinionCfg;
import com.icyl2extra.hostility.HostilityConfigText.SlotItem;
import com.icyl2extra.hostility.HostilityConfigText.TraitSetting;
import com.icyl2extra.hostility.HostilityOverrides;
import com.icyl2extra.network.ApplyHostilityConfigPayload;
import dev.xkmc.l2hostility.init.registrate.LHTraits;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.ISlotType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 莱特兰恶意数据包可视化编辑器。
 *
 * <p>六个标签页：实体 / 难度 / 词条 / 随从 / 饰品 / 名单。
 * 所有修改保存在内存中的 {@link HostilityConfigText}，点击「保存并应用」后发送给服务端写盘并重载。
 */
public class HostilityConfigScreen extends Screen {

    private static final int PANEL_W = 420;
    private static final int PANEL_H = 268;
    private static final String[] TABS = {"实体", "难度", "词条", "随从", "饰品", "名单"};
    private static final int TAB_W = 62;
    private static final int TAB_H = 16;
    private static final int TAB_GAP = 4;
    private static final int ROW_H = 12;
    private static final int TRAIT_ROW_H = 14;
    private static final int TRAIT_CELL_W = 38;
    private static final int TRAIT_BLACK_W = 14;
    private static final int TRAIT_CAP_W = 14;
    private static final int CURIO_ROW_H = 16;
    /** 候选下拉最多同时显示的条数，超出部分用滚轮翻看 */
    private static final int SUGGEST_ROWS = 8;
    private static final String DEFAULT_ENCHANTS = "minecraft:vanishing_curse,l2hostility:vanish";

    private static final int COL_BG = 0xE6121216;
    private static final int COL_BORDER = 0xFF6E6E78;
    private static final int COL_ACCENT = 0xFFC03A3A;
    private static final int COL_TEXT = 0xFFE8E8EC;
    private static final int COL_DIM = 0xFF9A9AA2;
    private static final int COL_SEL = 0x503C6E8C;

    /** 全部生物实体 ID 缓存（首次使用时构建） */
    private static List<String> ALL_MOB_IDS;
    /** 全部词条 ID 缓存（首次使用时构建） */
    private static List<String> ALL_TRAIT_IDS;
    /** 全部物品 ID 缓存（首次使用时构建） */
    private static List<String> ALL_ITEM_IDS;

    private final HostilityConfigText doc;

    private int x0;
    private int y0;
    private int tab;
    private int selected;
    private int scroll;

    private int traitScroll;
    private int minionSel;

    private EditBox boxEntityId;

    private EditBox boxBase;
    private EditBox boxMin;
    private EditBox boxScale;
    private EditBox boxVar;
    private EditBox boxHealth;
    private EditBox boxAttack;
    private EditBox boxApplyChance;
    private EditBox boxTraitChance;
    private EditBox boxSuppression;
    private EditBox boxMinSpawn;
    private EditBox boxMaxLevel;
    private EditBox boxMaxTraits;
    private EditBox boxPreset;

    /** 词条表格中共享的单元格编辑器 */
    private EditBox traitCellBox;
    private String cellTrait;
    private int cellColumn = -1;
    /** 当前选中查看条件的词条 */
    private String traitSel;
    private EditBox traitCondLv;
    private EditBox traitCondChance;
    private EditBox traitCondId;

    private EditBox boxMinionId;
    private EditBox boxCooldown;
    private EditBox boxMaxCount;
    private EditBox boxSpawnRange;
    private EditBox boxLinkDistance;
    private EditBox boxMinLevel;
    private EditBox boxMaxHealth;

    private EditBox boxWhite;
    private EditBox boxBlack;

    /** 饰品层：共享单元格编辑器 */
    private EditBox curioCellBox;
    private String curioSlot;
    private int curioIndex;
    private int curioField = -1;
    private int curioScroll;
    private final List<String> expandedSlots = new ArrayList<>();

    private EditBox suggestBox;
    private int suggestY;
    private boolean suggestItems;
    private List<String> suggestions = Collections.emptyList();
    /** 候选下拉的滚动位置（按条目计） */
    private int suggestScroll;
    /** 上一次计算候选时的输入内容，用于在输入变化时把滚动条归零 */
    private String suggestQuery = "";
    private EditBox suggestScrollOwner;
    private final List<AbstractWidget> hiddenBySuggestion = new ArrayList<>();

    private final List<Label> labels = new ArrayList<>();
    private final List<Hint> hints = new ArrayList<>();

    public HostilityConfigScreen() {
        super(Component.literal(tr("莱特兰恶意数据包编辑器")));
        this.doc = HostilityConfigText.read(HostilityOverrides.configFile());
    }

    @Override
    protected void init() {
        x0 = (width - PANEL_W) / 2;
        y0 = (height - PANEL_H) / 2;
        if (y0 < 4) y0 = 4;
        rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        clearBoxes();
        labels.clear();
        hints.clear();
        suggestions = Collections.emptyList();
        suggestBox = null;
        suggestItems = false;
        hiddenBySuggestion.clear();
        cellTrait = null;
        cellColumn = -1;
        curioSlot = null;
        curioField = -1;
        buildBottom();
        buildTabWidgets();
    }

    private void clearBoxes() {
        boxEntityId = null;
        boxBase = boxMin = boxScale = boxVar = boxHealth = boxAttack = null;
        boxApplyChance = boxTraitChance = boxSuppression = null;
        boxMinSpawn = boxMaxLevel = boxMaxTraits = boxPreset = null;
        traitCellBox = null;
        traitCondLv = traitCondChance = traitCondId = null;
        boxMinionId = boxCooldown = boxMaxCount = boxSpawnRange = null;
        boxLinkDistance = boxMinLevel = boxMaxHealth = null;
        boxWhite = boxBlack = null;
        curioCellBox = null;
    }

    private void buildBottom() {
        addRenderableWidget(Button.builder(Component.literal(tr("保存并应用")), b -> save())
                .bounds(x0 + PANEL_W - 196, y0 + PANEL_H - 24, 104, 18).build());
        addRenderableWidget(Button.builder(Component.literal(tr("取消")), b -> onClose())
                .bounds(x0 + PANEL_W - 86, y0 + PANEL_H - 24, 76, 18).build());
        if (tab == 0) {
            // 第一层的添加 / 删除按钮，位于「保存并应用」正上方
            addRenderableWidget(Button.builder(Component.literal(tr("添加实体")), b -> addEntity())
                    .bounds(x0 + PANEL_W - 196, y0 + PANEL_H - 46, 104, 18).build());
            addRenderableWidget(Button.builder(Component.literal(tr("删除选中")), b -> removeSelected())
                    .bounds(x0 + PANEL_W - 86, y0 + PANEL_H - 46, 76, 18).build());
        }
    }

    private void buildTabWidgets() {
        int fx = fx();
        int fy = fy();
        int fw = fw();
        switch (tab) {
            case 0 -> {
                boxEntityId = edit(fx, fy + 8, fw, "输入实体 ID（如 minecraft:zombie）");
                addRenderableWidget(boxEntityId);
                suggestBox = boxEntityId;
                suggestY = fy + 26;
            }
            case 1 -> {
                int half = (fw - 8) / 2;
                Map<String, String> src = currentDifficulty();
                boxBase = field(fx, fy + 14, half, "30", "base 基础等级",
                        src.getOrDefault("base", "30"),
                        "base 基础等级：怪物等级的基准值。",
                        "最终等级 ≈ base + 玩家难度 × scale，再按 variation 随机浮动，且不低于 min。");
                boxMin = field(fx + half + 8, fy + 14, half, "200", "min 最低等级",
                        src.getOrDefault("min", "200"),
                        "min 最低等级：等级下限。",
                        "计算出的等级低于该值时按该值处理；0 表示不设下限。");
                boxScale = field(fx, fy + 49, half, "0", "scale 难度系数",
                        src.getOrDefault("scale", "0"),
                        "scale 难度系数：玩家难度每提高 1 点，怪物等级增加多少。",
                        "0 表示该实体等级不随玩家难度成长。");
                boxVar = field(fx + half + 8, fy + 49, half, "0", "variation 随机浮动",
                        src.getOrDefault("variation", "0"),
                        "variation 随机浮动：等级在基准值上下的波动幅度。",
                        "0 表示固定不变；数值越大，同种怪物的等级差异越大。");
                boxHealth = field(fx, fy + 84, half, "1", "healthScale 生命加成缩放",
                        src.getOrDefault("healthScale", "1"),
                        "healthScale 生命加成缩放：只缩放莱特兰按恶意等级提供的生命加成，不缩放原版生命。",
                        "最终生命 = 原版生命 ×（1 + 等级生命加成 × healthScale）。",
                        "1 = 加成不变；2 = 加成翻倍；0 = 没有等级带来的生命加成。",
                        "注意：这里填的是「加成的倍率」，不是生命值倍数。");
                boxAttack = field(fx + half + 8, fy + 84, half, "1", "attackScale 攻击加成缩放",
                        src.getOrDefault("attackScale", "1"),
                        "attackScale 攻击加成缩放：只缩放莱特兰按恶意等级提供的攻击加成，不缩放原版攻击。",
                        "最终伤害 =（原版伤害）×（1 + 等级攻击加成 × attackScale）。",
                        "1 = 加成不变；2 = 加成翻倍；0 = 没有等级带来的攻击加成。",
                        "注意：这里填的是「加成的倍率」，不是攻击力倍数。");
                int q = (fw - 12) / 4;
                boxApplyChance = field(fx, fy + 119, q, "1", "难度概率",
                        src.getOrDefault("apply_chance", "1"),
                        "apply_chance 难度生效概率乘数。",
                        "与其他配置乘算；1 = 不改变，0 = 该实体不获得难度加成。");
                boxTraitChance = field(fx + q + 4, fy + 119, q, "1", "词条概率",
                        src.getOrDefault("trait_chance", "1"),
                        "trait_chance 词条生成概率乘数。",
                        "1 = 正常生成词条；0.5 = 词条出现概率减半；0 = 不生成随机词条。");
                boxSuppression = field(fx + (q + 4) * 2, fy + 119, q, "0", "抑制",
                        src.getOrDefault("suppression", "0"),
                        "suppression 抑制系数：降低该实体获得的等级/难度。",
                        "0 = 不抑制；数值越大抑制越强。");
                boxMaxTraits = field(fx + (q + 4) * 3, fy + 119, q, "-1", "词条上限",
                        src.getOrDefault("maxTraitCount", "-1"),
                        "maxTraitCount 词条数量上限。",
                        "-1 或 0 = 使用默认上限；填写正整数则限制该实体的词条数量。");
                boxMinSpawn = field(fx, fy + 154, q, "0", "最低等级",
                        src.getOrDefault("minSpawnLevel", "0"),
                        "minSpawnLevel 生成时允许的最低等级。",
                        "低于该等级的生成会被跳过；0 = 不限制。");
                boxMaxLevel = field(fx + q + 4, fy + 154, q, "0", "最高等级",
                        src.getOrDefault("maxLevel", "0"),
                        "maxLevel 生成时允许的最高等级。",
                        "高于该等级的生成会被跳过；0 = 不限制。");
                boxPreset = field(fx + (q + 4) * 2, fy + 154, q, "0", "仅预设(0/1)",
                        src.getOrDefault("presetTraitsOnly", "0"),
                        "presetTraitsOnly 是否只使用预设词条。",
                        "1 = 只获得上面「词条」页中预设的词条，不再随机附词条；0 = 正常随机。");
            }
            case 2 -> {
                if (selectedEntity() != null) {
                    traitCellBox = edit(0, 0, TRAIT_CELL_W, "");
                    traitCellBox.setMaxLength(16);
                    traitCellBox.setVisible(false);
                    addRenderableWidget(traitCellBox);
                    if (traitSel != null) {
                        TraitSetting s = traitSetting(selectedEntity(), traitSel);
                        int dy = traitDetailTop();
                        traitCondLv = edit(fx() + 26, dy, 40, "等级");
                        traitCondLv.setValue(s.condLv);
                        addRenderableWidget(traitCondLv);
                        traitCondChance = edit(fx() + 70, dy, 44, "概率");
                        traitCondChance.setValue(s.condChance);
                        addRenderableWidget(traitCondChance);
                        traitCondId = edit(fx() + 118, dy, fw() - 120, "进度 ID");
                        traitCondId.setValue(s.condId);
                        addRenderableWidget(traitCondId);
                    }
                }
            }
            case 3 -> {
                addRenderableWidget(Button.builder(Component.literal("◀"), b -> switchMinion(-1))
                        .bounds(fx + fw - 152, fy, 18, 16).build());
                addRenderableWidget(Button.builder(Component.literal("▶"), b -> switchMinion(1))
                        .bounds(fx + fw - 130, fy, 18, 16).build());
                addRenderableWidget(Button.builder(Component.literal(tr("＋ 新增")), b -> addMinion())
                        .bounds(fx + fw - 104, fy, 48, 16).build());
                addRenderableWidget(Button.builder(Component.literal(tr("－ 删除")), b -> removeMinion())
                        .bounds(fx + fw - 52, fy, 52, 16).build());
                addHint(fx + fw - 152, fy, 18, 16,
                        "上一个随从", "切换前自动保存当前随从的修改。");
                addHint(fx + fw - 130, fy, 18, 16,
                        "下一个随从", "切换前自动保存当前随从的修改。");
                addHint(fx + fw - 104, fy, 48, 16,
                        "新增随从", "为当前实体添加一个新的随从配置。");
                addHint(fx + fw - 52, fy, 52, 16,
                        "删除随从", "删除当前显示的随从配置。");
                MinionCfg m = currentMinion();
                if (m != null) {
                    int half = (fw - 8) / 2;
                    boxMinionId = edit(fx, fy + 22, fw, "随从实体 ID（如 minecraft:zombie）");
                    boxMinionId.setValue(m.type);
                    addRenderableWidget(boxMinionId);
                    suggestBox = boxMinionId;
                    suggestY = fy + 40;

                    boxCooldown = field(fx, fy + 57, half, "1200", "cooldown 冷却(ticks)",
                            m.cooldown,
                            "cooldown 冷却：两次生成随从之间的间隔（tick）。",
                            "20 tick = 1 秒，1200 = 60 秒。");
                    boxMaxCount = field(fx + half + 8, fy + 57, half, "10", "maxCount 数量上限",
                            m.maxCount,
                            "maxCount 数量上限：领主同时拥有的该种随从最大数量。");
                    boxSpawnRange = field(fx, fy + 83, half, "20", "spawnRange 生成范围",
                            m.spawnRange,
                            "spawnRange 生成范围：在领主周围多少格内生成随从。");
                    boxLinkDistance = field(fx + half + 8, fy + 83, half, "40", "linkDistance 链接距离",
                            m.linkDistance,
                            "linkDistance 链接距离：超过该距离随从与领主断开链接。",
                            "断链后是否消失由 discardOnUnlink 决定。");
                    boxMinLevel = field(fx, fy + 109, half, "0", "minLevel 最低等级",
                            m.minLevel,
                            "minLevel 最低等级：随从继承等级所需的最低恶意等级。");
                    boxMaxHealth = field(fx + half + 8, fy + 109, half, "20", "maxHealth% 生命百分比",
                            m.maxHealthPercentage,
                            "maxHealthPercentage 生命百分比：随从生命值相对领主的百分比。",
                            "20 表示随从生命为领主的 20%。");

                    addToggle(fx, fy + 128, half, "复制等级", m2 -> m2.copyLevel, (m2, v) -> m2.copyLevel = v,
                            "copyLevel 复制等级：随从是否继承领主的恶意等级。");
                    addToggle(fx + half + 8, fy + 128, half, "复制词条", m2 -> m2.copyTrait, (m2, v) -> m2.copyTrait = v,
                            "copyTrait 复制词条：随从是否继承领主的词条。");
                    addToggle(fx, fy + 146, half, "保护领主", m2 -> m2.protectMaster, (m2, v) -> m2.protectMaster = v,
                            "protectMaster 保护领主：随从存在时领主是否免疫伤害。");
                    addToggle(fx + half + 8, fy + 146, half, "断链消失", m2 -> m2.discardOnUnlink, (m2, v) -> m2.discardOnUnlink = v,
                            "discardOnUnlink 断链消失：与领主失去链接时随从是否直接消失。");
                }
            }
            case 4 -> {
                if (selectedEntity() != null) {
                    curioCellBox = edit(0, 0, fw - 60, "");
                    curioCellBox.setVisible(false);
                    addRenderableWidget(curioCellBox);
                }
            }
            case 5 -> {
                boxWhite = labeledBox(fx, fy + 8, "level.whitelist（叠加）", doc.levelWhitelist);
                boxBlack = labeledBox(fx, fy + 44, "level.blacklist（叠加）", doc.levelBlacklist);
                addRenderableWidget(Button.builder(Component.literal(tr("按第 0 层实体填入白名单")), b -> {
                    commit();
                    doc.levelWhitelist = String.join(",", doc.entities);
                    if (boxWhite != null) boxWhite.setValue(doc.levelWhitelist);
                }).bounds(fx, fy + 78, fw, 18).build());
            }
        }
    }

    /**
     * 以中文原文作为翻译键；在 en_us.json 中提供对应英文即可切换语言。
     *
     * <p>键缺失时回退为原文，因此中文环境下无需额外维护 zh_cn 条目。
     * 带 %s 占位符的文本同样可用，缺失翻译时按原文格式化。
     */
    private static String tr(String key, Object... args) {
        String pattern = net.minecraft.locale.Language.getInstance().getOrDefault(key);
        return args.length == 0 ? pattern : String.format(pattern, args);
    }

    /** 带字段名前缀标签与悬停说明的输入框 */
    private EditBox field(int x, int y, int w, String hint, String label, String value, String... tip) {
        labels.add(new Label(x, y - 10, tr(label)));
        EditBox box = edit(x, y, w, hint);
        box.setValue(value == null ? "" : value);
        addRenderableWidget(box);
        List<Component> lines = new ArrayList<>();
        for (String line : tip) {
            lines.add(Component.literal(tr(line)));
        }
        hints.add(new Hint(x, y - 11, w, 28, lines));
        return box;
    }

    private void addToggle(int x, int y, int w, String label,
                           Function<MinionCfg, Boolean> getter,
                           BiConsumer<MinionCfg, Boolean> setter,
                           String... tip) {
        MinionCfg m = currentMinion();
        boolean on = m != null && Boolean.TRUE.equals(getter.apply(m));
        addRenderableWidget(Button.builder(Component.literal(tr(label) + "：" + tr(on ? "开" : "关")), b -> {
            commitMinion();
            MinionCfg cur = currentMinion();
            if (cur != null) {
                setter.accept(cur, !Boolean.TRUE.equals(getter.apply(cur)));
                rebuild();
            }
        }).bounds(x, y, w, 16).build());
        List<Component> lines = new ArrayList<>();
        for (String line : tip) {
            lines.add(Component.literal(tr(line)));
        }
        hints.add(new Hint(x, y, w, 16, lines));
    }

    private void addHint(int x, int y, int w, int h, String... tip) {
        List<Component> lines = new ArrayList<>();
        for (String line : tip) {
            lines.add(Component.literal(tr(line)));
        }
        hints.add(new Hint(x, y, w, h, lines));
    }

    private EditBox edit(int x, int y, int w, String hint) {
        EditBox box = new EditBox(this.font, x, y, w, 16, Component.empty());
        box.setMaxLength(4096);
        box.setHint(Component.literal(tr(hint)).withStyle(ChatFormatting.DARK_GRAY));
        return box;
    }

    private EditBox labeledBox(int x, int y, String label, String value) {
        EditBox box = edit(x, y, fw(), label);
        box.setValue(value == null ? "" : value);
        addRenderableWidget(box);
        return box;
    }

    private static List<String> allMobIds() {
        if (ALL_MOB_IDS == null) {
            List<String> ids = new ArrayList<>();
            for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
                // getBaseClass() 在 1.21.1 恒为 Entity.class，改用生成类别判断是否为生物
                if (type != null && type.getCategory() != MobCategory.MISC) {
                    ids.add(id.toString());
                }
            }
            Collections.sort(ids);
            ALL_MOB_IDS = ids;
        }
        return ALL_MOB_IDS;
    }

    private static List<String> allTraitIds() {
        if (ALL_TRAIT_IDS == null) {
            List<String> ids = new ArrayList<>();
            try {
                for (ResourceLocation id : LHTraits.TRAITS.get().keySet()) {
                    ids.add(id.toString());
                }
            } catch (Throwable ignored) {
                // 注册表尚未同步时保持为空
            }
            Collections.sort(ids);
            ALL_TRAIT_IDS = ids;
        }
        return ALL_TRAIT_IDS;
    }

    /** 输入时按前缀匹配，超出 8 条的部分可用滚轮翻看 */
    private void refreshSuggestions() {
        EditBox box = suggestBox;
        if (box == null) {
            suggestions = Collections.emptyList();
            suggestScroll = 0;
            suggestQuery = "";
            suggestScrollOwner = null;
            return;
        }
        String raw = box.getValue().trim().toLowerCase();
        // 未聚焦时不弹候选，否则已有内容会让下拉常驻，遮挡其它字段的说明
        if (!box.isFocused()) {
            suggestions = Collections.emptyList();
            return;
        }
        if (!raw.equals(suggestQuery) || box != suggestScrollOwner) {
            suggestScroll = 0;
            suggestQuery = raw;
            suggestScrollOwner = box;
        }
        if (raw.isEmpty()) {
            suggestions = Collections.emptyList();
            return;
        }
        List<String> out = new ArrayList<>();
        List<String> pool = suggestItems ? allItemIds() : allMobIds();
        for (String id : pool) {
            String lower = id.toLowerCase();
            if (lower.startsWith(raw) || (!raw.contains(":") && lower.startsWith("minecraft:" + raw))) {
                out.add(id);
            }
        }
        suggestions = out;
    }

    /** 候选下拉当前实际绘制 / 可点击的条目数 */
    private int suggestRows() {
        return Math.min(SUGGEST_ROWS, suggestions.size());
    }

    /** 候选下拉的第一条对应的 suggestions 下标 */
    private int suggestStart() {
        int max = Math.max(0, suggestions.size() - suggestRows());
        if (suggestScroll > max) suggestScroll = max;
        if (suggestScroll < 0) suggestScroll = 0;
        return suggestScroll;
    }

    private static List<String> allItemIds() {
        if (ALL_ITEM_IDS == null) {
            List<String> ids = new ArrayList<>();
            for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
                ids.add(id.toString());
            }
            Collections.sort(ids);
            ALL_ITEM_IDS = ids;
        }
        return ALL_ITEM_IDS;
    }

    private int fx() {
        return x0 + 170;
    }

    private int fy() {
        return y0 + 44;
    }

    private int fw() {
        return PANEL_W - 182;
    }

    private int fh() {
        return PANEL_H - 96;
    }

    private int lx() {
        return x0 + 10;
    }

    private int lTop() {
        return y0 + 48;
    }

    private int lw() {
        return 150;
    }

    private int lh() {
        return PANEL_H - 104;
    }

    private int listTop() {
        return lTop() + 16;
    }

    private int listRows() {
        return Math.max(1, (lh() - 18) / ROW_H);
    }

    private int listBottom() {
        return listTop() + listRows() * ROW_H;
    }

    private int traitTop() {
        return fy() + 12;
    }

    private int traitRows() {
        int rows = Math.max(1, (fh() - 14) / TRAIT_ROW_H);
        // 选中词条后底部要留出条件编辑行
        return traitSel == null ? rows : Math.max(1, rows - 2);
    }

    private int traitDetailTop() {
        return traitTop() + traitRows() * TRAIT_ROW_H + 2;
    }

    private int freeColX() {
        return fx() + fw() - TRAIT_BLACK_W - 4 - TRAIT_CAP_W - 4
                - TRAIT_CELL_W - 4 - TRAIT_CELL_W;
    }

    private int minColX() {
        return freeColX() + TRAIT_CELL_W + 4;
    }

    private int capColX() {
        return minColX() + TRAIT_CELL_W + 4;
    }

    private int blackColX() {
        return capColX() + TRAIT_CAP_W + 4;
    }

    private List<String> listEntries() {
        return switch (tab) {
            case 0, 2, 3, 4 -> doc.entities;
            case 1 -> {
                List<String> list = new ArrayList<>();
                list.add(tr("（默认配置）"));
                list.addAll(doc.entities);
                yield list;
            }
            default -> Collections.emptyList();
        };
    }

    /** 当前选中的实体 ID；返回 null 表示「默认配置」或没有选中项 */
    private String selectedEntity() {
        int i = tab == 1 ? selected - 1 : selected;
        if (i < 0 || i >= doc.entities.size()) return null;
        return doc.entities.get(i);
    }

    private Map<String, String> currentDifficulty() {
        String id = selectedEntity();
        if (id == null) return doc.defaults;
        return doc.overrides.getOrDefault(id, doc.defaults);
    }

    private LinkedHashMap<String, TraitSetting> traitMap(String entity) {
        return doc.traits.computeIfAbsent(entity, k -> new LinkedHashMap<>());
    }

    private TraitSetting traitSetting(String entity, String trait) {
        return traitMap(entity).computeIfAbsent(trait, k -> new TraitSetting());
    }

    private List<MinionCfg> masterList(String entity) {
        return doc.masters.computeIfAbsent(entity, k -> new ArrayList<>());
    }

    private MinionCfg currentMinion() {
        String e = selectedEntity();
        if (e == null) return null;
        List<MinionCfg> list = doc.masters.get(e);
        if (list == null || minionSel < 0 || minionSel >= list.size()) return null;
        return list.get(minionSel);
    }

    // ==================== 第 0 层操作 ====================

    private void addEntity() {
        if (boxEntityId == null) return;
        String id = boxEntityId.getValue().trim();
        if (id.isEmpty()) return;
        if (!id.contains(":")) id = "minecraft:" + id;
        if (doc.entities.contains(id)) {
            selected = doc.entities.indexOf(id);
            scrollTo(selected);
            return;
        }
        doc.entities.add(id);
        selected = doc.entities.size() - 1;
        scrollTo(selected);
    }

    private void removeSelected() {
        int i = selected;
        if (i < 0 || i >= doc.entities.size()) return;
        String id = doc.entities.remove(i);
        doc.overrides.remove(id);
        doc.traits.remove(id);
        doc.masters.remove(id);
        doc.curios.remove(id);
        selected = Math.max(0, i - 1);
        scrollTo(selected);
    }

    // ==================== 第 4 层（随从）操作 ====================

    private void addMinion() {
        String e = selectedEntity();
        if (e == null) return;
        commitMinion();
        List<MinionCfg> list = masterList(e);
        MinionCfg m = new MinionCfg();
        list.add(m);
        minionSel = list.size() - 1;
        rebuild();
    }

    private void removeMinion() {
        String e = selectedEntity();
        if (e == null) return;
        List<MinionCfg> list = doc.masters.get(e);
        if (list == null || minionSel < 0 || minionSel >= list.size()) return;
        list.remove(minionSel);
        if (list.isEmpty()) doc.masters.remove(e);
        minionSel = Math.max(0, minionSel - 1);
        rebuild();
    }

    private void switchMinion(int delta) {
        String e = selectedEntity();
        if (e == null) return;
        List<MinionCfg> list = doc.masters.get(e);
        if (list == null || list.size() <= 1) return;
        commitMinion();
        minionSel = Math.floorMod(minionSel + delta, list.size());
        rebuild();
    }

    // ==================== 提交 ====================

    private void commit() {
        switch (tab) {
            case 1 -> commitDifficulty();
            case 2 -> {
                commitTraitCell();
                commitTraitCond();
            }
            case 3 -> commitMinion();
            case 4 -> commitCurioCell();
            case 5 -> {
                if (boxWhite == null) return;
                doc.levelWhitelist = boxWhite.getValue().trim();
                doc.levelBlacklist = boxBlack.getValue().trim();
            }
            default -> {
            }
        }
    }

    private void commitDifficulty() {
        if (boxBase == null) return;
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put("base", boxBase.getValue().trim());
        values.put("min", boxMin.getValue().trim());
        values.put("scale", boxScale.getValue().trim());
        values.put("variation", boxVar.getValue().trim());
        values.put("healthScale", boxHealth.getValue().trim());
        values.put("attackScale", boxAttack.getValue().trim());
        values.put("apply_chance", boxApplyChance.getValue().trim());
        values.put("trait_chance", boxTraitChance.getValue().trim());
        values.put("suppression", boxSuppression.getValue().trim());
        values.put("minSpawnLevel", boxMinSpawn.getValue().trim());
        values.put("maxLevel", boxMaxLevel.getValue().trim());
        values.put("maxTraitCount", boxMaxTraits.getValue().trim());
        values.put("presetTraitsOnly", boxPreset.getValue().trim());
        String id = selectedEntity();
        if (id == null) {
            doc.defaults.clear();
            doc.defaults.putAll(values);
        } else {
            // 始终写入该实体的完整覆盖，确保界面上的数值一定会落到数据包
            doc.overrides.put(id, values);
        }
    }

    private void commitTraitCell() {
        if (traitCellBox == null || cellTrait == null || cellColumn < 0) return;
        String entity = selectedEntity();
        if (entity != null) {
            TraitSetting s = traitSetting(entity, cellTrait);
            String v = traitCellBox.getValue().trim();
            if (cellColumn == 0) s.free = v;
            else s.min = v;
        }
        traitCellBox.setVisible(false);
        cellTrait = null;
        cellColumn = -1;
    }

    /** 提交底部条件编辑行的等级 / 概率 / 进度 ID */
    private void commitTraitCond() {
        if (traitSel == null || traitCondLv == null) return;
        String entity = selectedEntity();
        if (entity == null) return;
        TraitSetting s = traitSetting(entity, traitSel);
        s.condLv = traitCondLv.getValue().trim();
        s.condChance = traitCondChance.getValue().trim();
        s.condId = traitCondId.getValue().trim();
    }

    private void commitMinion() {
        MinionCfg m = currentMinion();
        if (m == null || boxMinionId == null) return;
        m.type = boxMinionId.getValue().trim();
        m.cooldown = boxCooldown.getValue().trim();
        m.maxCount = boxMaxCount.getValue().trim();
        m.spawnRange = boxSpawnRange.getValue().trim();
        m.linkDistance = boxLinkDistance.getValue().trim();
        m.minLevel = boxMinLevel.getValue().trim();
        m.maxHealthPercentage = boxMaxHealth.getValue().trim();
    }

    private void save() {
        commit();
        PacketDistributor.sendToServer(new ApplyHostilityConfigPayload(doc.toFileText()));
        if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    private void scrollTo(int index) {
        int rows = listRows();
        if (index < scroll) scroll = index;
        if (index >= scroll + rows) scroll = index - rows + 1;
        if (scroll < 0) scroll = 0;
    }

    // ==================== 渲染 ====================

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gg, mouseX, mouseY, partialTick);
        refreshSuggestions();
        applySuggestionVisibility();
        boolean sug = suggestBox != null && !suggestions.isEmpty();
        drawFrame(gg);
        drawTabs(gg, mouseX, mouseY);
        drawList(gg);
        drawTabContent(gg, mouseX, mouseY, sug);
        if (!sug) drawLabels(gg);
        for (Renderable renderable : this.renderables) {
            renderable.render(gg, mouseX, mouseY, partialTick);
        }
        gg.drawCenteredString(this.font, this.title, x0 + PANEL_W / 2, y0 + 6, COL_TEXT);
        drawHint(gg);
        drawSuggestions(gg, mouseX, mouseY);
        if (!sug) drawHoverTip(gg, mouseX, mouseY);
    }

    /** 候选列表展开时，隐藏会被它遮住的控件，避免文字与下方字段叠在一起 */
    private void applySuggestionVisibility() {
        for (AbstractWidget widget : hiddenBySuggestion) {
            widget.visible = true;
        }
        hiddenBySuggestion.clear();
        if (suggestBox == null || suggestions.isEmpty()) return;
        int top = suggestY - 1;
        int bottom = suggestY + suggestRows() * ROW_H + 1;
        int left = fx();
        int right = fx() + fw();
        for (Renderable renderable : this.renderables) {
            if (renderable instanceof AbstractWidget widget && widget != suggestBox && widget.visible
                    && widget.getX() < right && widget.getX() + widget.getWidth() > left
                    && widget.getY() < bottom && widget.getY() + widget.getHeight() > top) {
                widget.visible = false;
                hiddenBySuggestion.add(widget);
            }
        }
    }

    private void drawLabels(GuiGraphics gg) {
        for (Label label : labels) {
            gg.drawString(this.font, label.text(), label.x(), label.y(), COL_DIM);
        }
    }

    private void drawTabContent(GuiGraphics gg, int mouseX, int mouseY, boolean sug) {
        switch (tab) {
            case 0 -> {
                if (sug) return;
                gg.drawString(this.font, tr("输入实体 ID 时自动显示候选补全"), fx() + 2, fy() + 52, COL_DIM);
                gg.drawString(this.font, tr("回车或点下方「添加实体」加入列表"), fx() + 2, fy() + 64, COL_DIM);
                gg.drawString(this.font, tr("已添加实体：%s 个", doc.entities.size()), fx() + 2, fy() + 80, COL_TEXT);
            }
            case 1 -> {
                // 字段自身的标签与悬停说明已足够，这里不再重复绘制提示文字
            }
            case 2 -> drawTraitTable(gg, mouseX, mouseY);
            case 3 -> drawMinionPanel(gg, sug);
            case 4 -> drawCurioPanel(gg, mouseX, mouseY);
            default -> {
                int y = fy() + 104;
                gg.drawString(this.font, tr("本名单为叠加（合并），不覆盖内置名单"), fx() + 2, y, COL_DIM);
                gg.drawString(this.font, tr("莱特兰内置名单仍然生效，此处只做补充"), fx() + 2, y + 12, COL_DIM);
                gg.drawString(this.font, tr("留空表示不额外添加"), fx() + 2, y + 24, COL_DIM);
            }
        }
    }

    private void drawTraitTable(GuiGraphics gg, int mouseX, int mouseY) {
        String entity = selectedEntity();
        if (entity == null) {
            gg.drawString(this.font, tr("请先在「实体」页添加并选中一个实体"), fx() + 2, fy() + 4, COL_DIM);
            return;
        }
        List<String> ids = allTraitIds();
        if (ids.isEmpty()) {
            gg.drawString(this.font, tr("未读取到词条注册表（请进入世界后再打开）"), fx() + 2, fy() + 4, COL_DIM);
            return;
        }

        int freeX = freeColX();
        int minX = minColX();
        int capX = capColX();
        int blackX = blackColX();

        gg.drawString(this.font, tr("词条（共 %s）", ids.size()), fx() + 2, fy(), COL_DIM);
        gg.drawString(this.font, "free", freeX, fy(), COL_DIM);
        gg.drawString(this.font, "min", minX, fy(), COL_DIM);
        gg.drawString(this.font, tr("封"), capX, fy(), COL_DIM);
        gg.drawString(this.font, tr("禁"), blackX, fy(), COL_DIM);
        gg.fill(fx(), fy() + 10, fx() + fw(), fy() + 11, COL_BORDER);

        int rows = traitRows();
        int maxScroll = Math.max(0, ids.size() - rows);
        if (traitScroll > maxScroll) traitScroll = maxScroll;
        if (traitScroll < 0) traitScroll = 0;

        LinkedHashMap<String, TraitSetting> map = doc.traits.get(entity);

        for (int i = 0; i < rows; i++) {
            int idx = traitScroll + i;
            if (idx >= ids.size()) break;
            String id = ids.get(idx);
            int ry = traitTop() + i * TRAIT_ROW_H;
            boolean hover = mouseX >= fx() && mouseX < fx() + fw()
                    && mouseY >= ry && mouseY < ry + TRAIT_ROW_H;
            if (hover) {
                gg.fill(fx(), ry, fx() + fw(), ry + TRAIT_ROW_H, 0x22FFFFFF);
            }
            TraitSetting s = map == null ? null : map.get(id);
            if (traitSel != null && traitSel.equals(id)) {
                gg.fill(fx(), ry, freeX - 2, ry + TRAIT_ROW_H, 0x333C6E8C);
            }
            String text = this.font.plainSubstrByWidth(id, freeX - fx() - 6);
            gg.drawString(this.font, text, fx() + 2, ry + 3, COL_TEXT);

            boolean editingFree = cellTrait != null && cellTrait.equals(id) && cellColumn == 0;
            boolean editingMin = cellTrait != null && cellTrait.equals(id) && cellColumn == 1;
            drawTraitCell(gg, freeX, ry, s == null ? "" : s.free, editingFree);
            drawTraitCell(gg, minX, ry, s == null ? "" : s.min, editingMin);
            drawTraitCheck(gg, capX, ry, s != null && s.cap);
            drawTraitCheck(gg, blackX, ry, s != null && s.black);
        }

        if (traitSel != null) {
            int dy = traitDetailTop();
            gg.fill(fx(), dy - 2, fx() + fw(), dy - 1, COL_BORDER);
            gg.drawString(this.font, tr("条件"), fx() + 2, dy + 4, COL_DIM);
        }

        if (ids.size() > rows) {
            int barH = Math.max(10, (rows * TRAIT_ROW_H) * rows / ids.size());
            int barY = traitTop() + (rows * TRAIT_ROW_H - barH) * traitScroll / Math.max(1, maxScroll);
            gg.fill(fx() + fw() - 2, traitTop(), fx() + fw(), traitTop() + rows * TRAIT_ROW_H, 0x40000000);
            gg.fill(fx() + fw() - 2, barY, fx() + fw(), barY + barH, COL_BORDER);
        }
    }

    private void drawTraitCell(GuiGraphics gg, int x, int ry, String value, boolean editing) {
        gg.fill(x, ry + 1, x + TRAIT_CELL_W, ry + TRAIT_ROW_H - 1, 0x30000000);
        gg.fill(x, ry + TRAIT_ROW_H - 1, x + TRAIT_CELL_W, ry + TRAIT_ROW_H, 0x40FFFFFF);
        if (editing) return;
        boolean blank = value == null || value.isBlank();
        String text = blank ? "0" : value;
        gg.drawString(this.font, this.font.plainSubstrByWidth(text, TRAIT_CELL_W - 4),
                x + 2, ry + 3, blank ? 0xFF5E5E66 : COL_TEXT);
    }

    /** 绘制 10×10 的勾选框（cap / blacklist 共用） */
    private void drawTraitCheck(GuiGraphics gg, int x, int ry, boolean on) {
        gg.fill(x, ry + 2, x + 10, ry + 12, on ? COL_ACCENT : 0x30000000);
        gg.fill(x, ry + 2, x + 10, ry + 3, COL_BORDER);
        gg.fill(x, ry + 11, x + 10, ry + 12, COL_BORDER);
        gg.fill(x, ry + 2, x + 1, ry + 12, COL_BORDER);
        gg.fill(x + 9, ry + 2, x + 10, ry + 12, COL_BORDER);
        if (on) {
            gg.drawString(this.font, "✓", x + 1, ry + 2, COL_TEXT);
        }
    }

    private void drawMinionPanel(GuiGraphics gg, boolean sug) {
        String entity = selectedEntity();
        if (entity == null) {
            gg.drawString(this.font, tr("请先在「实体」页添加并选中一个实体"), fx() + 2, fy() + 22, COL_DIM);
            return;
        }
        List<MinionCfg> list = doc.masters.get(entity);
        int size = list == null ? 0 : list.size();
        String title = size == 0 ? tr("暂无随从") : tr("随从 %s / %s", minionSel + 1, size);
        gg.drawString(this.font, title, fx() + 2, fy() + 4, size == 0 ? COL_DIM : COL_TEXT);
        if (size == 0 && !sug) {
            gg.drawString(this.font, tr("点击右上角「＋ 新增」添加随从"), fx() + 2, fy() + 34, COL_DIM);
            gg.drawString(this.font, tr("用 ◀ ▶ 切换随从，每个随从可独立配置"), fx() + 2, fy() + 46, COL_DIM);
        }
    }

    // ==================== 第 5 层（饰品） ====================

    private record CurioRow(String slot, int size, int index, int field, boolean header) {
    }

    /** 该实体可用的栏位与每个栏位的容量；前六个固定为装备栏（主手/副手/头盔/胸甲/护腿/靴子） */
    private Map<String, Integer> slotSizes(String entity) {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("equipment/mainhand", 1);
        out.put("equipment/offhand", 1);
        out.put("equipment/head", 1);
        out.put("equipment/chest", 1);
        out.put("equipment/legs", 1);
        out.put("equipment/feet", 1);
        try {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(entity));
            if (type != null) {
                for (var entry : CuriosApi.getEntitySlots(type).entrySet()) {
                    out.put(entry.getKey(), Math.max(1, entry.getValue().getSize()));
                }
            }
        } catch (Throwable ignored) {
        }
        if (out.size() == 6) {
            try {
                for (var entry : CuriosApi.getSlots().entrySet()) {
                    out.put(entry.getKey(), Math.max(1, entry.getValue().getSize()));
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 栏位显示名：装备栏用中文，Curios 栏位直接显示 ID */
    private String slotLabel(String slot) {
        return switch (slot) {
            case "equipment/mainhand" -> tr("主手");
            case "equipment/offhand" -> tr("副手");
            case "equipment/head" -> tr("头盔");
            case "equipment/chest" -> tr("胸甲");
            case "equipment/legs" -> tr("护腿");
            case "equipment/feet" -> tr("靴子");
            default -> slot;
        };
    }

    private List<SlotItem> curioItems(String entity, String slot, int size) {
        List<SlotItem> list = doc.curios
                .computeIfAbsent(entity, k -> new LinkedHashMap<>())
                .computeIfAbsent(slot, k -> new ArrayList<>());
        while (list.size() < size) {
            list.add(new SlotItem());
        }
        return list;
    }

    private SlotItem curioItem(String entity, CurioRow row) {
        List<SlotItem> list = curioItems(entity, row.slot(), row.size());
        if (row.index() < 0 || row.index() >= list.size()) return null;
        return list.get(row.index());
    }

    private List<CurioRow> curioRows(Map<String, Integer> sizes) {
        List<CurioRow> rows = new ArrayList<>();
        for (var entry : sizes.entrySet()) {
            rows.add(new CurioRow(entry.getKey(), entry.getValue(), -1, -1, true));
            if (expandedSlots.contains(entry.getKey())) {
                for (int i = 0; i < entry.getValue(); i++) {
                    rows.add(new CurioRow(entry.getKey(), entry.getValue(), i, 0, false));
                    rows.add(new CurioRow(entry.getKey(), entry.getValue(), i, 1, false));
                    // field 2：同一行的 chance 与 level 两个小格
                    rows.add(new CurioRow(entry.getKey(), entry.getValue(), i, 2, false));
                }
            }
        }
        return rows;
    }

    private int curioTop() {
        return fy() + 14;
    }

    private int curioVisibleRows() {
        return Math.max(1, (fh() - 16) / CURIO_ROW_H);
    }

    private int curioChanceX() {
        return fx() + 34;
    }

    private int curioChanceW() {
        return 48;
    }

    private int curioLevelX() {
        return fx() + 108;
    }

    private int curioLevelW() {
        return 48;
    }

    private int curioWeightX() {
        return fx() + 182;
    }

    private int curioWeightW() {
        return 48;
    }

    private void drawCurioPanel(GuiGraphics gg, int mouseX, int mouseY) {
        String entity = selectedEntity();
        if (entity == null) {
            gg.drawString(this.font, tr("请先在「实体」页添加并选中一个实体"), fx() + 2, fy() + 4, COL_DIM);
            return;
        }
        Map<String, Integer> sizes = slotSizes(entity);
        if (sizes.isEmpty()) {
            gg.drawString(this.font, tr("未读取到 Curios 栏位（请进入世界后再打开）"), fx() + 2, fy() + 4, COL_DIM);
            return;
        }
        gg.drawString(this.font, tr("栏位（点击展开）"), fx() + 2, fy(), COL_DIM);
        String cap = tr("容量");
        gg.drawString(this.font, cap, fx() + fw() - this.font.width(cap) - 14, fy(), COL_DIM);
        gg.fill(fx(), fy() + 10, fx() + fw(), fy() + 11, COL_BORDER);

        List<CurioRow> rows = curioRows(sizes);
        int visible = curioVisibleRows();
        int maxScroll = Math.max(0, rows.size() - visible);
        if (curioScroll > maxScroll) curioScroll = maxScroll;
        if (curioScroll < 0) curioScroll = 0;

        int cellX = fx() + 52;
        int cellW = fw() - 58;
        // 候选列表展开时，其下方不再绘制行文本（GUI 文字总是后于背景填充绘制，否则会叠在一起）
        int cutoff = suggestBox == curioCellBox && !suggestions.isEmpty() ? suggestY - 1 : Integer.MAX_VALUE;

        for (int i = 0; i < visible; i++) {
            int idx = curioScroll + i;
            if (idx >= rows.size()) break;
            CurioRow row = rows.get(idx);
            int ry = curioTop() + i * CURIO_ROW_H;
            if (ry >= cutoff) break;
            boolean hover = mouseX >= fx() && mouseX < fx() + fw()
                    && mouseY >= ry && mouseY < ry + CURIO_ROW_H;
            if (row.header()) {
                boolean open = expandedSlots.contains(row.slot());
                gg.fill(fx(), ry, fx() + fw(), ry + CURIO_ROW_H - 1,
                        hover ? COL_SEL : open ? 0x40FFFFFF : 0x20FFFFFF);
                gg.drawString(this.font, (open ? "▾ " : "▸ ") + slotLabel(row.slot()), fx() + 4, ry + 4, COL_TEXT);
                String text = row.slot().startsWith("equipment/")
                        ? tr("装备栏")
                        : tr("最多 %s 个", row.size());
                gg.drawString(this.font, text, fx() + fw() - this.font.width(text) - 6, ry + 4, COL_DIM);
            } else if (row.field() == 2) {
                SlotItem si = curioItem(entity, row);
                boolean editingChance = row.slot().equals(curioSlot)
                        && row.index() == curioIndex && curioField == 2;
                boolean editingLevel = row.slot().equals(curioSlot)
                        && row.index() == curioIndex && curioField == 3;
                boolean editingWeight = row.slot().equals(curioSlot)
                        && row.index() == curioIndex && curioField == 4;
                gg.drawString(this.font, tr("概率"), fx() + 12, ry + 4, COL_DIM);
                drawCurioCell(gg, curioChanceX(), ry, curioChanceW(),
                        si == null ? "" : si.chance, "1", editingChance);
                gg.drawString(this.font, tr("等级"), fx() + 86, ry + 4, COL_DIM);
                drawCurioCell(gg, curioLevelX(), ry, curioLevelW(),
                        si == null ? "" : si.level, "1", editingLevel);
                gg.drawString(this.font, tr("权重"), fx() + 160, ry + 4, COL_DIM);
                drawCurioCell(gg, curioWeightX(), ry, curioWeightW(),
                        si == null ? "" : si.weight, "100", editingWeight);
            } else {
                boolean editing = row.slot().equals(curioSlot)
                        && row.index() == curioIndex && row.field() == curioField;
                gg.drawString(this.font, row.field() == 0 ? tr("饰品%s", row.index() + 1) : tr("附魔"),
                        fx() + 12, ry + 4, COL_DIM);
                SlotItem si = curioItem(entity, row);
                String value = si == null ? "" : row.field() == 0 ? si.item : si.enchants;
                String placeholder = row.field() == 0 ? tr("（空）") : DEFAULT_ENCHANTS;
                drawCurioCell(gg, cellX, ry, cellW, value, placeholder, editing);
            }
        }

        if (rows.size() > visible) {
            int barH = Math.max(10, (visible * CURIO_ROW_H) * visible / rows.size());
            int barY = curioTop() + (visible * CURIO_ROW_H - barH) * curioScroll / Math.max(1, maxScroll);
            gg.fill(fx() + fw() - 2, curioTop(), fx() + fw(), curioTop() + visible * CURIO_ROW_H, 0x40000000);
            gg.fill(fx() + fw() - 2, barY, fx() + fw(), barY + barH, COL_BORDER);
        }
    }

    private void drawCurioCell(GuiGraphics gg, int x, int ry, int w, String value,
                               String placeholder, boolean editing) {
        gg.fill(x, ry + 1, x + w, ry + CURIO_ROW_H - 2, 0x30000000);
        gg.fill(x, ry + CURIO_ROW_H - 2, x + w, ry + CURIO_ROW_H - 1, 0x40FFFFFF);
        if (editing) return;
        boolean blank = value == null || value.isBlank();
        String text = blank ? placeholder : value;
        gg.drawString(this.font, this.font.plainSubstrByWidth(text, w - 6),
                x + 3, ry + 4, blank ? 0xFF5E5E66 : COL_TEXT);
    }

    private boolean curioClick(double mx, double my) {
        String entity = selectedEntity();
        if (entity == null || curioCellBox == null) return false;
        if (mx < fx() || mx >= fx() + fw()) return false;
        if (my < curioTop() || my >= curioTop() + curioVisibleRows() * CURIO_ROW_H) return false;
        List<CurioRow> rows = curioRows(slotSizes(entity));
        int idx = curioScroll + (int) ((my - curioTop()) / CURIO_ROW_H);
        if (idx < 0 || idx >= rows.size()) return false;
        CurioRow row = rows.get(idx);
        int ry = curioTop() + (int) ((my - curioTop()) / CURIO_ROW_H) * CURIO_ROW_H;
        if (row.header()) {
            commitCurioCell();
            if (!expandedSlots.remove(row.slot())) {
                expandedSlots.add(row.slot());
            }
            return true;
        }
        int cellX = fx() + 52;
        int cellW = fw() - 58;
        if (row.field() == 2) {
            if (mx >= curioChanceX() && mx < curioChanceX() + curioChanceW()) {
                openCurioCell(entity, row, 2, curioChanceX(), ry, curioChanceW());
                return true;
            }
            if (mx >= curioLevelX() && mx < curioLevelX() + curioLevelW()) {
                openCurioCell(entity, row, 3, curioLevelX(), ry, curioLevelW());
                return true;
            }
            if (mx >= curioWeightX() && mx < curioWeightX() + curioWeightW()) {
                openCurioCell(entity, row, 4, curioWeightX(), ry, curioWeightW());
                return true;
            }
            return false;
        }
        if (mx < cellX || mx >= cellX + cellW) return false;
        openCurioCell(entity, row, row.field(), cellX, ry, cellW);
        return true;
    }

    private void openCurioCell(String entity, CurioRow row, int field, int x, int y, int w) {
        commitCurioCell();
        SlotItem si = curioItem(entity, row);
        if (si == null) return;
        curioSlot = row.slot();
        curioIndex = row.index();
        curioField = field;
        curioCellBox.setX(x);
        curioCellBox.setY(y + 1);
        curioCellBox.setWidth(w);
        curioCellBox.setHeight(CURIO_ROW_H - 2);
        String value = switch (field) {
            case 0 -> si.item;
            case 1 -> si.enchants;
            case 2 -> si.chance;
            case 3 -> si.level;
            default -> si.weight;
        };
        curioCellBox.setValue(value);
        curioCellBox.setVisible(true);
        curioCellBox.setFocused(true);
        setFocused(curioCellBox);
        curioCellBox.setCursorPosition(curioCellBox.getValue().length());
        curioCellBox.setHighlightPos(curioCellBox.getValue().length());
        if (field == 0) {
            suggestBox = curioCellBox;
            suggestItems = true;
            suggestY = y + CURIO_ROW_H;
        } else {
            suggestBox = null;
            suggestions = Collections.emptyList();
        }
    }

    private void commitCurioCell() {
        if (curioCellBox == null || curioSlot == null || curioIndex < 0 || curioField < 0) return;
        String entity = selectedEntity();
        if (entity != null) {
            int size = slotSizes(entity).getOrDefault(curioSlot, curioIndex + 1);
            List<SlotItem> items = curioItems(entity, curioSlot, size);
            if (curioIndex < items.size()) {
                SlotItem si = items.get(curioIndex);
                String value = curioCellBox.getValue().trim();
                if (curioField == 0) {
                    si.item = value;
                    if (si.enchants.isBlank()) si.enchants = DEFAULT_ENCHANTS;
                } else if (curioField == 1) {
                    si.enchants = value;
                } else if (curioField == 2) {
                    si.chance = value.isEmpty() ? "1" : value;
                } else if (curioField == 3) {
                    si.level = value.isEmpty() ? "1" : value;
                } else if (curioField == 4) {
                    si.weight = value.isEmpty() ? "100" : value;
                }
            }
        }
        curioCellBox.setVisible(false);
        curioSlot = null;
        curioIndex = -1;
        curioField = -1;
        if (suggestBox == curioCellBox) {
            suggestBox = null;
            suggestions = Collections.emptyList();
        }
    }

    private void drawSuggestions(GuiGraphics gg, int mouseX, int mouseY) {
        if (suggestBox == null) return;
        refreshSuggestions();
        if (suggestions.isEmpty()) return;
        int sx = fx();
        int sy = suggestY;
        int sw = fw();
        int rows = suggestRows();
        int start = suggestStart();
        int height = rows * ROW_H;
        gg.fill(sx - 1, sy - 1, sx + sw + 1, sy + height + 1, 0xFF0C0C10);
        gg.fill(sx - 1, sy - 1, sx + sw + 1, sy, COL_BORDER);
        for (int i = 0; i < rows; i++) {
            int ry = sy + i * ROW_H;
            boolean hover = mouseX >= sx && mouseX < sx + sw && mouseY >= ry && mouseY < ry + ROW_H;
            if (hover) gg.fill(sx, ry, sx + sw, ry + ROW_H, COL_SEL);
            String text = this.font.plainSubstrByWidth(suggestions.get(start + i), sw - 8);
            gg.drawString(this.font, text, sx + 4, ry + 2, hover ? COL_TEXT : COL_DIM);
        }
        // 条目多于可视行数时绘制滚动条，提示可用滚轮查看更多
        if (suggestions.size() > rows) {
            int total = suggestions.size();
            int barH = Math.max(8, height * rows / total);
            int maxScroll = Math.max(1, total - rows);
            int barY = sy + (height - barH) * start / maxScroll;
            gg.fill(sx + sw - 2, sy, sx + sw, sy + height, 0x40000000);
            gg.fill(sx + sw - 2, barY, sx + sw, barY + barH, COL_BORDER);
        }
    }

    private void drawHoverTip(GuiGraphics gg, int mouseX, int mouseY) {
        for (Hint hint : hints) {
            if (mouseX >= hint.x() && mouseX < hint.x() + hint.w()
                    && mouseY >= hint.y() && mouseY < hint.y() + hint.h()) {
                gg.renderComponentTooltip(this.font, hint.lines(), mouseX, mouseY);
                return;
            }
        }
    }

    private void drawFrame(GuiGraphics gg) {
        gg.fill(x0, y0, x0 + PANEL_W, y0 + PANEL_H, COL_BG);
        gg.fill(x0, y0, x0 + PANEL_W, y0 + 1, COL_BORDER);
        gg.fill(x0, y0 + PANEL_H - 1, x0 + PANEL_W, y0 + PANEL_H, COL_BORDER);
        gg.fill(x0, y0, x0 + 1, y0 + PANEL_H, COL_BORDER);
        gg.fill(x0 + PANEL_W - 1, y0, x0 + PANEL_W, y0 + PANEL_H, COL_BORDER);

        int s = 8;
        gg.fill(x0 + 2, y0 + 2, x0 + 2 + s, y0 + 3, COL_ACCENT);
        gg.fill(x0 + 2, y0 + 2, x0 + 3, y0 + 2 + s, COL_ACCENT);
        gg.fill(x0 + PANEL_W - 2 - s, y0 + 2, x0 + PANEL_W - 2, y0 + 3, COL_ACCENT);
        gg.fill(x0 + PANEL_W - 3, y0 + 2, x0 + PANEL_W - 2, y0 + 2 + s, COL_ACCENT);
        gg.fill(x0 + 2, y0 + PANEL_H - 3, x0 + 2 + s, y0 + PANEL_H - 2, COL_ACCENT);
        gg.fill(x0 + 2, y0 + PANEL_H - 2 - s, x0 + 3, y0 + PANEL_H - 2, COL_ACCENT);
        gg.fill(x0 + PANEL_W - 2 - s, y0 + PANEL_H - 3, x0 + PANEL_W - 2, y0 + PANEL_H - 2, COL_ACCENT);
        gg.fill(x0 + PANEL_W - 3, y0 + PANEL_H - 2 - s, x0 + PANEL_W - 2, y0 + PANEL_H - 2, COL_ACCENT);

        gg.fill(lx(), lTop(), lx() + lw(), lTop() + lh(), 0x40000000);
        gg.fill(lx(), lTop(), lx() + lw(), lTop() + 1, COL_BORDER);
        gg.fill(lx(), lTop() + lh() - 1, lx() + lw(), lTop() + lh(), COL_BORDER);
    }

    private void drawTabs(GuiGraphics gg, int mouseX, int mouseY) {
        for (int i = 0; i < TABS.length; i++) {
            int tx = tabX(i);
            int ty = tabY();
            boolean active = i == tab;
            boolean hover = mouseX >= tx && mouseX < tx + TAB_W && mouseY >= ty && mouseY < ty + TAB_H;
            gg.fill(tx, ty, tx + TAB_W, ty + TAB_H, active ? 0xFF2A2A32 : hover ? 0xFF222229 : 0xFF18181E);
            if (active) {
                gg.fill(tx, ty + TAB_H - 2, tx + TAB_W, ty + TAB_H, COL_ACCENT);
            }
            gg.drawCenteredString(this.font, tr(TABS[i]), tx + TAB_W / 2, ty + 4,
                    active ? COL_TEXT : COL_DIM);
        }
    }

    private void drawList(GuiGraphics gg) {
        String header = tab == 5 ? tr("名单") : tr("实体列表");
        gg.drawString(this.font, header, lx() + 5, lTop() + 4, COL_DIM);
        if (tab == 5) {
            gg.drawString(this.font, tr("此页无需列表"), lx() + 8, listTop() + 6, COL_DIM);
            return;
        }
        List<String> entries = listEntries();
        int rows = listRows();
        int maxScroll = Math.max(0, entries.size() - rows);
        if (scroll > maxScroll) scroll = maxScroll;
        if (scroll < 0) scroll = 0;

        if (entries.isEmpty()) {
            gg.drawString(this.font, tr("（暂无条目）"), lx() + 8, listTop() + 6, COL_DIM);
            return;
        }

        for (int i = 0; i < rows; i++) {
            int idx = scroll + i;
            if (idx >= entries.size()) break;
            int ry = listTop() + i * ROW_H;
            boolean selRow = idx == selected;
            if (selRow) {
                gg.fill(lx() + 1, ry - 1, lx() + lw() - 1, ry + ROW_H - 2, COL_SEL);
            }
            String text = entries.get(idx);
            if (text.isEmpty()) text = tr("（空）");
            text = this.font.plainSubstrByWidth(text, lw() - 12);
            gg.drawString(this.font, text, lx() + 5, ry, selRow ? COL_TEXT : COL_DIM);
        }

        if (entries.size() > rows) {
            int barH = Math.max(10, (rows * ROW_H) * rows / entries.size());
            int barY = listTop() + (rows * ROW_H - barH) * scroll / Math.max(1, maxScroll);
            gg.fill(lx() + lw() - 3, listTop(), lx() + lw() - 1, listTop() + rows * ROW_H, 0x40000000);
            gg.fill(lx() + lw() - 3, barY, lx() + lw() - 1, barY + barH, COL_BORDER);
        }
    }

    private void drawHint(GuiGraphics gg) {
        int y = y0 + PANEL_H - 19;
        String hint = switch (tab) {
            case 0 -> tr("第 0 层：实体清单");
            case 1 -> tr("第 2 层：难度（悬停字段查看说明）");
            case 2 -> tr("第 3 层：词条（滚轮滚动）");
            case 3 -> tr("第 4 层：领主随从");
            case 4 -> tr("第 5 层：饰品（点击栏位展开）");
            default -> tr("恶意等级生效名单");
        };
        gg.drawString(this.font, hint, x0 + 10, y, COL_DIM);
    }

    private int tabX(int i) {
        return x0 + 10 + i * (TAB_W + TAB_GAP);
    }

    private int tabY() {
        return y0 + 22;
    }

    private int listRowAt(double mx, double my) {
        if (tab == 5) return -1;
        if (mx < lx() || mx >= lx() + lw()) return -1;
        if (my < listTop() || my >= listBottom()) return -1;
        int row = (int) ((my - listTop()) / ROW_H);
        int idx = scroll + row;
        if (idx >= listEntries().size()) return -1;
        return idx;
    }

    private void acceptSuggestion(int idx) {
        if (idx < 0 || idx >= suggestions.size()) return;
        String value = suggestions.get(idx);
        if (tab == 0 && boxEntityId != null) {
            boxEntityId.setValue(value);
            addEntity();
        } else if (tab == 3 && boxMinionId != null) {
            boxMinionId.setValue(value);
            commitMinion();
        } else if (tab == 4 && curioCellBox != null && suggestBox == curioCellBox) {
            curioCellBox.setValue(value);
            commitCurioCell();
        }
        suggestions = Collections.emptyList();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (suggestBox != null && !suggestions.isEmpty()) {
            int sx = fx();
            int sy = suggestY;
            int sw = fw();
            if (mx >= sx && mx < sx + sw && my >= sy - 1 && my < sy + suggestRows() * ROW_H + 1) {
                int idx = suggestStart() + (int) ((my - sy) / ROW_H);
                acceptSuggestion(idx);
                return true;
            }
        }

        if (traitCellBox != null && traitCellBox.isVisible()
                && mx >= traitCellBox.getX() && mx < traitCellBox.getX() + traitCellBox.getWidth()
                && my >= traitCellBox.getY() && my < traitCellBox.getY() + traitCellBox.getHeight()) {
            return super.mouseClicked(mx, my, button);
        }
        if (curioCellBox != null && curioCellBox.isVisible()
                && mx >= curioCellBox.getX() && mx < curioCellBox.getX() + curioCellBox.getWidth()
                && my >= curioCellBox.getY() && my < curioCellBox.getY() + curioCellBox.getHeight()) {
            return super.mouseClicked(mx, my, button);
        }

        if (super.mouseClicked(mx, my, button)) return true;

        for (int i = 0; i < TABS.length; i++) {
            int tx = tabX(i);
            int ty = tabY();
            if (mx >= tx && mx < tx + TAB_W && my >= ty && my < ty + TAB_H) {
                commit();
                tab = i;
                // 切换标签时尽量保留当前选中项，避免数值看起来被还原
                int size = listEntries().size();
                selected = Math.min(selected, Math.max(0, size - 1));
                scroll = 0;
                traitScroll = 0;
                minionSel = 0;
                curioScroll = 0;
                expandedSlots.clear();
                traitSel = null;
                rebuild();
                return true;
            }
        }

        int idx = listRowAt(mx, my);
        if (idx >= 0) {
            commit();
            selected = idx;
            traitScroll = 0;
            minionSel = 0;
            curioScroll = 0;
            expandedSlots.clear();
            traitSel = null;
            if (tab == 1 || tab == 2 || tab == 3) {
                rebuild();
            }
            return true;
        }

        if (tab == 2) {
            return traitCellClick(mx, my);
        }
        if (tab == 4) {
            return curioClick(mx, my);
        }
        return false;
    }

    private boolean traitCellClick(double mx, double my) {
        String entity = selectedEntity();
        List<String> ids = allTraitIds();
        if (entity == null || ids.isEmpty() || traitCellBox == null) return false;
        if (mx < fx() || mx >= fx() + fw()) return false;
        if (my < traitTop() || my >= traitTop() + traitRows() * TRAIT_ROW_H) return false;
        int row = (int) ((my - traitTop()) / TRAIT_ROW_H);
        int idx = traitScroll + row;
        if (idx < 0 || idx >= ids.size()) return false;
        String traitId = ids.get(idx);
        int ry = traitTop() + row * TRAIT_ROW_H;

        int freeX = freeColX();
        int minX = minColX();
        int capX = capColX();
        int blackX = blackColX();
        if (mx >= blackX && mx < blackX + 10) {
            commitTraitCell();
            TraitSetting s = traitSetting(entity, traitId);
            s.black = !s.black;
            return true;
        }
        if (mx >= capX && mx < capX + 10) {
            commitTraitCell();
            TraitSetting s = traitSetting(entity, traitId);
            s.cap = !s.cap;
            return true;
        }
        if (mx >= freeX && mx < freeX + TRAIT_CELL_W) {
            openTraitCell(entity, traitId, 0, freeX, ry);
            return true;
        }
        if (mx >= minX && mx < minX + TRAIT_CELL_W) {
            openTraitCell(entity, traitId, 1, minX, ry);
            return true;
        }
        if (mx < freeX - 2) {
            // 点击词条名称：展开 / 收起底部的条件编辑行
            commitTraitCell();
            commitTraitCond();
            traitSel = traitId.equals(traitSel) ? null : traitId;
            rebuild();
            return true;
        }
        return false;
    }

    private void openTraitCell(String entity, String traitId, int column, int x, int y) {
        commitTraitCell();
        TraitSetting s = traitSetting(entity, traitId);
        cellTrait = traitId;
        cellColumn = column;
        traitCellBox.setX(x);
        traitCellBox.setY(y + 1);
        traitCellBox.setWidth(TRAIT_CELL_W);
        traitCellBox.setHeight(TRAIT_ROW_H - 1);
        traitCellBox.setValue(column == 0 ? s.free : s.min);
        traitCellBox.setVisible(true);
        traitCellBox.setFocused(true);
        setFocused(traitCellBox);
        traitCellBox.setCursorPosition(traitCellBox.getValue().length());
        traitCellBox.setHighlightPos(traitCellBox.getValue().length());
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        // 候选下拉展开时，滚轮优先翻看候选列表
        if (suggestBox != null && !suggestions.isEmpty()
                && mx >= fx() && mx < fx() + fw()
                && my >= suggestY - 1 && my < suggestY + suggestRows() * ROW_H + 1) {
            int maxScroll = Math.max(0, suggestions.size() - suggestRows());
            suggestScroll = dy > 0 ? Math.max(0, suggestScroll - 1) : Math.min(maxScroll, suggestScroll + 1);
            return true;
        }
        if (tab == 2 && mx >= fx() && mx < fx() + fw()
                && my >= traitTop() && my < traitTop() + traitRows() * TRAIT_ROW_H) {
            commitTraitCell();
            int maxScroll = Math.max(0, allTraitIds().size() - traitRows());
            traitScroll = dy > 0 ? Math.max(0, traitScroll - 1) : Math.min(maxScroll, traitScroll + 1);
            return true;
        }
        if (tab == 4 && mx >= fx() && mx < fx() + fw()
                && my >= curioTop() && my < curioTop() + curioVisibleRows() * CURIO_ROW_H) {
            commitCurioCell();
            String entity = selectedEntity();
            int total = entity == null ? 0 : curioRows(slotSizes(entity)).size();
            int maxScroll = Math.max(0, total - curioVisibleRows());
            curioScroll = dy > 0 ? Math.max(0, curioScroll - 1) : Math.min(maxScroll, curioScroll + 1);
            return true;
        }
        if (tab != 5 && mx >= lx() && mx < lx() + lw() && my >= listTop() && my < listBottom()) {
            int rows = listRows();
            int maxScroll = Math.max(0, listEntries().size() - rows);
            scroll = dy > 0 ? Math.max(0, scroll - 1) : Math.min(maxScroll, scroll + 1);
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (traitCellBox != null && traitCellBox.isVisible() && traitCellBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitTraitCell();
                return true;
            }
        }
        if (curioCellBox != null && curioCellBox.isVisible() && curioCellBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitCurioCell();
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (tab == 0) {
                addEntity();
                return true;
            }
            if (tab == 3) {
                commitMinion();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        commit();
        if (this.minecraft != null) {
            this.minecraft.setScreen(null);
        }
    }

    private record Label(int x, int y, String text) {
    }

    private record Hint(int x, int y, int w, int h, List<Component> lines) {
    }
}
