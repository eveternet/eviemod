package dev.eviemod.paintbrush;

import com.mojang.blaze3d.platform.InputConstants;

import dev.eviemod.compat.ClientUi;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.TextColor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import dev.eviemod.paintbrush.mixin.EditBoxSelectionAccessor;

public final class PaintBrushScreen extends CompactScreen {
    private static final int HORIZONTAL_INSET = 16;
    private static final int EDITOR_SIDE_PADDING = 5;
    private final net.minecraft.client.gui.screens.Screen parent;
    private final Map<UUID, Draft> drafts = new HashMap<>();
    private final List<ItemStack> fixtures;
    private ItemStack selected = ItemStack.EMPTY;
    private Draft draft;
    private int tab, x, y, w, h, left, contentWidth;
    private List<String> models;
    private String error = "";
    private EditBox nameBox;
    private ModelField modelField, variantField;
    private String shownSkin = "";
    private ImportedTextures.Prepared pendingTexture;
    private final List<EditorButton> styleButtons = new ArrayList<>();
    private final List<EditorButton> swatches = new ArrayList<>();
    private EditorButton colorSelection, dyeTab;
    private final Map<Identifier, Boolean> dyeModels = new HashMap<>();
    private int anchor, cursor;
    private boolean restoreNameFocus, offeredPicker, importing;
    private String status = "";
    private ImportedTextures.Preset texturePreset = ImportedTextures.Preset.HANDHELD;

    public PaintBrushScreen() { this(null, null); }
    PaintBrushScreen(List<ItemStack> fixtures) { this(null, fixtures); }
    PaintBrushScreen(net.minecraft.client.gui.screens.Screen parent, List<ItemStack> fixtures) {
        super(Component.literal("Paint Brush")); this.parent = parent; this.fixtures = fixtures;
        ItemStack held = minecraft.player != null ? minecraft.player.getMainHandItem()
            : fixtures != null && !fixtures.isEmpty() ? fixtures.getFirst() : ItemStack.EMPTY;
        if (SkyBlockUuid.read(held) != null) setItem(held);
    }

    private void chooseFile(java.util.concurrent.CompletableFuture<java.nio.file.Path> choice,
                            java.util.function.Consumer<java.nio.file.Path> selectedFile) {
        var selectedDraft = draft;
        choice.whenCompleteAsync((path, failure) -> {
            // An asynchronous chooser must not apply a file to another item or a closed editor.
            if (ClientUi.screen(minecraft) != this || draft != selectedDraft || tab != 0) return;
            if (failure != null) { error = "The file picker could not be opened."; rebuildWidgets(); }
            else if (path != null) selectedFile.accept(path);
        }, minecraft);
    }

    /** Builds the editor controls, including the searchable helmet texture catalog. */
    @Override protected void init() {
        updateViewport();
        clearWidgets(); swatches.clear(); styleButtons.clear(); nameBox = null; modelField = null; variantField = null; colorSelection = null; dyeTab = null;
        w = 440; h = 260; x = (viewWidth - w) / 2; y = (viewHeight - h) / 2;
        left = x + HORIZONTAL_INSET; contentWidth = w - 2 * HORIZONTAL_INSET;
        button("Done", x + w - 62, y + 8, 50, this::onClose);
        button("Choose item", left, y + 42, 98, () -> ClientUi.setScreen(minecraft, new InventoryPicker()));
        if (draft == null) return;
        String[] tabs = {"Model", "Dye", "Name", "Skin"};
        var visibleTabs = List.of(0, 1, 2, 3);
        if (!visibleTabs.contains(tab)) tab = 0;
        for (int i = 0; i < visibleTabs.size(); i++) {
            final int t = visibleTabs.get(i);
            var b = addRenderableWidget(new EditorButton(tabs[t], left + i * (contentWidth / visibleTabs.size()), y + 74,
                contentWidth / visibleTabs.size() - (i == visibleTabs.size() - 1 ? 0 : 2), () -> { tab = t; pendingTexture = null; error = ""; rebuildWidgets(); }, () -> tab == t));
            if (t == 1) { dyeTab = b; b.active = canDye(); }
            if (t == 3) b.active = HelmetSkins.supports(selected);
        }
        int body = y + 108;
        if (tab == 0 && pendingTexture != null) {
            button("Choose .mcmeta", left, body + 28, contentWidth, () -> {
                chooseFile(TextureImportClient.chooseMetadata(), this::finishTexture);
            });
            button("Use static image", left, body + 56, contentWidth / 2 - 3, () -> finishTexture(null));
            button("Cancel import", left + contentWidth / 2 + 3, body + 56, contentWidth / 2 - 3,
                () -> { pendingTexture = null; error = ""; rebuildWidgets(); });
        } else if (tab == 0) {
            if (!ImportedTextures.isImported(Identifier.tryParse(draft.model))) {
                modelField = addRenderableWidget(new ModelField(font, left, body, contentWidth, availableModels(), draft.model,
                    value -> { draft.model = value; draft.dirty[0] = true; error = ""; }));
            }
            if (ItemAppearance.supportsCustomTexture(selected)) {
                var presets = new ImportedTextures.Preset[] {ImportedTextures.Preset.BOW, ImportedTextures.Preset.SWORD, ImportedTextures.Preset.HANDHELD};
                for (int i = 0; i < presets.length; i++) {
                    var preset = presets[i];
                    addRenderableWidget(new EditorButton(preset.label, left + i * (contentWidth / 3), body + 28, contentWidth / 3 - (i == presets.length - 1 ? 0 : 2),
                        () -> { texturePreset = preset; rebuildWidgets(); }, () -> texturePreset == preset));
                }
                button("Import PNG & apply", left, body + 56, contentWidth, () -> {
                    chooseFile(TextureImportClient.choosePng(), path -> prepareTexture(path, null));
                });
            }
        } else if (tab == 1) {
            modelField = addRenderableWidget(new ModelField(font, left, body, contentWidth, DyePresets.names(), draft.dye,
                value -> { draft.dye = value; draft.dirty[1] = true; error = ""; }, true));
            int[] colors = {0xff88cc, 0xff5555, 0xffaa00, 0xffff55, 0x55ff55, 0x55ffff, 0x5555ff, 0xaa55ff, 0xffffff, 0x000000};
            for (int i = 0; i < colors.length; i++) {
                final int rgb = colors[i];
                var b = button("■", left + i * (contentWidth / 10), body + 28, contentWidth / 10 - 2,
                    () -> { draft.dye = ColorOverrides.format(rgb); draft.dirty[1] = true; rebuildWidgets(); });
                b.setMessage(Component.literal("■").withColor(rgb));
            }
        } else if (tab == 2) {
            nameBox = field("Custom name", left, body, contentWidth, draft.name.text(), 256, value -> {
                draft.name.edit(value); draft.dirty[2] = true; error = "";
            });
            String[] labels = {"Bold", "Italic", "Glitch", "Underline", "Strike"};
            for (int i = 0; i < 5; i++) {
                final int flag = i;
                var b = addRenderableWidget(new EditorButton(labels[i], left + i * (contentWidth / 5), body + 26, contentWidth / 5 - 3, () -> {
                    draft.name.toggle(anchor, cursor, flag); draft.dirty[2] = true; restoreNameFocus = true;
                }, () -> draft.name.enabled(anchor, cursor, flag)));
                styleButtons.add(b);
            }
            styleButtons.add(button("Default", left, body + 50, 70, () -> applyPreset(null)));
            for (int i = 0; i < NamePalette.COLORS.size(); i++) {
                var preset = NamePalette.COLORS.get(i);
                var swatch = button("", left + 72 + i * 21, body + 50, 20, () -> applyPreset(preset));
                swatches.add(swatch);
                swatch.setTooltip(Tooltip.create(Component.literal(preset.serialize().replace('_', ' '))));
                styleButtons.add(swatch);
            }
            field("Start color", left, body + 74, 108, draft.start, 7, value -> draft.start = value);
            field("End color (optional)", left + 114, body + 74, 134, draft.end, 7, value -> draft.end = value);
            colorSelection = button("Apply color", left + 254, body + 74, contentWidth - 254, () -> {
                try {
                    Integer start = optionalColor(draft.start);
                    if (start == null) throw new IllegalArgumentException("Enter a start color, e.g. #FF88CC.");
                    draft.name.color(anchor, cursor, start, optionalColor(draft.end)); draft.dirty[2] = true;
                    error = ""; restoreNameFocus = true;
                } catch (IllegalArgumentException e) { error = e.getMessage(); }
            });
            anchor = 0; cursor = 0; updateSelection();
        }
        if (tab == 3) {
            modelField = addRenderableWidget(new ModelField(font, left, body, contentWidth, HelmetSkinCatalog.names(), draft.skinName,
                value -> { if (!draft.skinName.equals(value)) draft.variant = "Default"; draft.skinName = value; draft.dirty[3] = true; error = ""; }, false, true,
                "Helmet texture", "Search helmet skins and defaults"));
            shownSkin = draft.skinName;
            var skin = HelmetSkinCatalog.find(draft.skinName);
            if (skin != null && !skin.variants().isEmpty()) {
                var variants = new ArrayList<>(List.of("Default")); variants.addAll(skin.variants().stream().map(HelmetSkinCatalog.Skin::name).toList());
                variantField = addRenderableWidget(new ModelField(font, left, body + 44, contentWidth, variants, draft.variant,
                    value -> { draft.variant = value; draft.dirty[3] = true; error = ""; }, false, true, "Skin variant", "Search colour or variant"));
            }
        }
        var applyButton = button("Apply", left, y + h - 37, contentWidth / 2 - 3, this::apply);
        applyButton.active = pendingTexture == null && (tab != 0 || !ImportedTextures.isImported(Identifier.tryParse(draft.model)));
        button("Reset", left + contentWidth / 2 + 3, y + h - 37, contentWidth / 2 - 3, this::reset).active = pendingTexture == null;
        if (importing) children().forEach(child -> { if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) widget.active = false; });
    }
    private EditorButton button(String label, int bx, int by, int bw, Runnable action) {
        return addRenderableWidget(new EditorButton(label, bx, by, bw, action, () -> false));
    }
    private EditBox field(String label, int fx, int fy, int fw, String value, int max, java.util.function.Consumer<String> changed) {
        var box = new EditBox(font, fx, fy, fw, 20, Component.literal(label));
        box.setMaxLength(max); box.setValue(value); box.setHint(Component.literal(label)); box.setResponder(text -> { changed.accept(text); });
        return addRenderableWidget(box);
    }
    @Override public void tick() {
        if (draft == null && !offeredPicker) {
            offeredPicker = true; ClientUi.setScreen(minecraft, new InventoryPicker()); return;
        }
        if (restoreNameFocus && nameBox != null) {
            restoreNameFocus = false; setFocused(nameBox); nameBox.setFocused(true);
        }
        if (tab == 3 && !shownSkin.equals(draft.skinName)) {
            var skin = HelmetSkinCatalog.find(draft.skinName);
            // Rebuild only after a valid skin choice; initial values never open suggestions.
            if (skin != null || variantField != null) { shownSkin = draft.skinName; rebuildWidgets(); }
        }
        if (dyeTab != null) dyeTab.active = !importing && canDye();
        updateSelection();
    }
    private void applyPreset(TextColor preset) {
        draft.name.preset(anchor, cursor, preset);
        draft.dirty[2] = true;
        error = "";
        restoreNameFocus = true;
    }

    private void updateSelection() {
        if (nameBox == null) return;
        if (nameBox.isFocused()) {
            anchor = ((EditBoxSelectionAccessor) nameBox).paintbrush$selectionAnchor(); cursor = nameBox.getCursorPosition();
        }
        boolean hasSelection = anchor != cursor;
        styleButtons.forEach(b -> b.active = hasSelection);
        if (colorSelection != null) colorSelection.active = hasSelection;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (variantField != null && variantField.isFocused() && variantField.keyPressed(event)) return true;
        if (modelField != null && modelField.isFocused() && (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_TAB || event.key() == InputConstants.KEY_DOWN || event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_RETURN)) {
            if (modelField.keyPressed(event)) return true;
        }
        return super.keyPressed(event);
    }
    private void select(ItemStack stack) {
        UUID id = SkyBlockUuid.read(stack); if (id == null) return;
        setItem(stack);
        error = ""; ClientUi.setScreen(minecraft, this);
    }
    private void setItem(ItemStack stack) {
        pendingTexture = null; selected = stack.copy();
        draft = drafts.computeIfAbsent(SkyBlockUuid.read(stack), uuid -> new Draft(stack));
        if ((tab == 1 && !canDye()) || (tab == 3 && !HelmetSkins.supports(stack))) tab = 0;
    }
    private boolean canDye() {
        if (draft == null || (draft.skin != null && HelmetSkins.supports(selected))) return false;
        if (draft.model.isBlank()) return ColorOverrides.isDyeable(selected);
        Identifier id = Identifier.tryParse(draft.model);
        if (id == null) return false;
        return dyeModels.computeIfAbsent(id, ItemAppearance::hasDyeTint);
    }
    private void apply() {
        if (importing) return;
        if (tab == 3) {
            try {
                HelmetSkins.requireReady();
                if (draft.skinName.isBlank()) { reset(); return; }
                var skin = HelmetSkinCatalog.find(draft.skinName);
                if (skin == null) throw new IllegalArgumentException("Choose a helmet skin from the list.");
                var choice = skin;
                if (!skin.variants().isEmpty() && !draft.variant.equalsIgnoreCase("Default")) {
                    choice = skin.variant(draft.variant);
                    if (choice == null) throw new IllegalArgumentException("Choose a colour or variant from the list.");
                }
                startImport(TextureImportClient.importSkin(choice), true, skin.name());
            } catch (Exception e) { error = e.getMessage(); }
            return;
        }
        try {
            PaintBrushClient.requireReady(tab); UUID uuid = SkyBlockUuid.read(selected);
            if (tab == 0) {
                Identifier id = draft.model.isBlank() ? null : Identifier.tryParse(draft.model);
                if (!draft.model.isBlank() && (id == null || !(availableModels().contains(id.toString())
                    || (ItemAppearance.supportsCustomTexture(selected) && ImportedTextures.isImported(id)
                        && !ImportedTextures.isHelmet(id) && TextureImportClient.available(id)))))
                    throw new IllegalArgumentException("Choose a model supplied by an active resource pack.");
                PaintBrushClient.models().set(uuid, id);
            } else if (tab == 1) {
                if (!canDye()) return;
                PaintBrushClient.colors().setValue(uuid, draft.dye);
            } else PaintBrushClient.names().setStyle(uuid, draft.name.styled());
            draft.dirty[tab] = false; error = "";
        } catch (Exception e) { error = e.getMessage(); }
    }
    private void reset() {
        if (importing) return;
        try {
            UUID uuid = SkyBlockUuid.read(selected);
            if (tab == 3) {
                HelmetSkins.requireReady(); HelmetSkins.store().set(uuid, null);
                draft.skin = null; draft.skinName = ""; draft.variant = "Default"; draft.dirty[3] = false;
                error = ""; rebuildWidgets(); return;
            }
            PaintBrushClient.requireReady(tab);
            if (tab == 0) { PaintBrushClient.models().set(uuid, null); draft.model = ""; }
            else if (tab == 1) { PaintBrushClient.colors().set(uuid, null); draft.dye = ""; }
            else { PaintBrushClient.names().setStyle(uuid, null); draft.name = new NameDocument(null); draft.start = ""; draft.end = ""; }
            draft.dirty[tab] = false; error = ""; rebuildWidgets();
        } catch (Exception e) { error = e.getMessage(); }
    }
    private void prepareTexture(java.nio.file.Path path, java.nio.file.Path metadata) {
        if (importing || !ItemAppearance.supportsCustomTexture(selected)) return;
        try { PaintBrushClient.requireReady(0); }
        catch (Exception e) { error = e.getMessage(); return; }
        importing = true; error = ""; status = "Reading PNG…"; rebuildWidgets();
        TextureImportClient.prepare(path, texturePreset).whenCompleteAsync((prepared, failure) -> {
            importing = false; status = "";
            if (failure != null) { error = failure.getCause() == null ? failure.getMessage() : failure.getCause().getMessage(); rebuildWidgets(); return; }
            pendingTexture = prepared;
            if (metadata != null || !prepared.likelyAnimated()) finishTexture(metadata);
            else rebuildWidgets();
        }, minecraft);
    }
    private void finishTexture(java.nio.file.Path metadata) {
        if (pendingTexture == null || importing) return;
        startImport(TextureImportClient.importPrepared(pendingTexture, metadata), false, "");
    }
    @Override public void onFilesDrop(List<java.nio.file.Path> files) {
        if (draft == null || importing || tab != 0 || !ItemAppearance.supportsCustomTexture(selected)) return;
        if (pendingTexture != null && files.size() == 1 && files.getFirst().toString().toLowerCase(Locale.ROOT).endsWith(".mcmeta")) {
            finishTexture(files.getFirst()); return;
        }
        var pngs = files.stream().filter(path -> path.toString().toLowerCase(Locale.ROOT).endsWith(".png")).toList();
        var metadata = files.stream().filter(path -> path.toString().toLowerCase(Locale.ROOT).endsWith(".mcmeta")).toList();
        if (pngs.size() != 1 || files.size() != 1 + metadata.size() || metadata.size() > 1) {
            error = "Choose one PNG, optionally with one .mcmeta file."; return;
        }
        prepareTexture(pngs.getFirst(), metadata.isEmpty() ? null : metadata.getFirst());
    }
    private void startImport(java.util.concurrent.CompletableFuture<Identifier> operation, boolean helmet, String skinName) {
        UUID uuid = SkyBlockUuid.read(selected);
        Draft target = draft;
        importing = true; error = ""; status = "Loading texture…"; rebuildWidgets();
        operation.whenCompleteAsync((id, failure) -> {
            importing = false; status = "";
            try {
                if (failure != null) throw new java.util.concurrent.CompletionException(failure);
                if (helmet) {
                    HelmetSkins.requireReady(); HelmetSkins.store().set(uuid, id);
                    target.skin = id; target.skinName = skinName; target.dirty[3] = false;
                } else {
                    PaintBrushClient.requireReady(0); PaintBrushClient.models().set(uuid, id);
                    target.model = id.toString(); target.dirty[0] = false; pendingTexture = null;
                }
                models = null; dyeModels.clear();
            } catch (Exception e) {
                Throwable cause = e; while (cause.getCause() != null) cause = cause.getCause();
                error = cause.getMessage() == null ? "The texture could not be imported." : cause.getMessage();
            }
            if (ClientUi.screen(minecraft) == this) rebuildWidgets();
        }, minecraft);
    }
    private static Integer optionalColor(String value) {
        if (value.isBlank()) return null;
        Integer color = ColorOverrides.parseHex(value);
        if (color == null) throw new IllegalArgumentException("Use six hex digits, e.g. #FF88CC.");
        return color;
    }
    private List<String> availableModels() {
        if (models == null) models = minecraft.getResourceManager().listResources("items", id -> id.getPath().endsWith(".json"))
            .keySet().stream().filter(id -> !id.getNamespace().equals(ImportedTextures.NAMESPACE))
            .map(id -> id.getNamespace() + ":" + id.getPath().substring(6, id.getPath().length() - 5)).sorted().toList();
        return models;
    }
    @Override protected void renderContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        updateSelection();
        g.fill(0, 0, viewWidth, viewHeight, 0x99000000);
        EditorTheme.panel(g, x, y, w, h);
        g.pose().pushMatrix();
        g.pose().translate(x + (w - font.width("Paint Brush")) / 2f, y + 14);
        g.text(font, "Paint Brush", 0, 0, 0xffcccccc);
        g.pose().popMatrix();
        EditorTheme.inset(g, left - EDITOR_SIDE_PADDING, y + 101, contentWidth + 2 * EDITOR_SIDE_PADDING, 105);
        if (draft == null) g.text(font, "Choose an item to customize", left, y + 112, 0xffcccccc);
        if (draft != null) {
            var preview = selected.copy(); preview.remove(DataComponents.CUSTOM_DATA);
            try {
                var id = ItemAppearance.previewModel(selected.get(DataComponents.ITEM_MODEL), draft.model);
                if (ImportedTextures.isImported(id) && (!ItemAppearance.supportsCustomTexture(selected) || !TextureImportClient.available(id)))
                    id = selected.get(DataComponents.ITEM_MODEL);
                if (id != null) preview.set(DataComponents.ITEM_MODEL, id);
                if (draft.skin != null && HelmetSkins.supports(selected) && TextureImportClient.available(draft.skin))
                    preview = HelmetSkins.preview(preview, draft.skin);
                var dyeValue = DyePresets.normalize(draft.dye);
                Integer rgb = dyeValue == null ? null : DyePresets.colorAt(dyeValue, System.currentTimeMillis()); if (rgb != null && canDye()) preview.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
                var name = draft.name.styled();
                if (name != null) preview.set(DataComponents.CUSTOM_NAME, name.renderOver(selected.getOrDefault(DataComponents.CUSTOM_NAME, selected.getItemName())));
            } catch (IllegalArgumentException ignored) {}
            g.item(preview, left + 112, y + 44);
            g.enableScissor(left + 134, y + 42, x + w - 12, y + 64);
            g.text(font, preview.getHoverName(), left + 134, y + 48, -1); g.disableScissor();
            if (tab == 1) g.text(font, "Type to search · ↑/↓ browse · Tab selects", left, y + 184, 0xffaaaebd);
            if (tab == 3 && variantField != null) g.text(font, "Colour / variant", left, y + 140, 0xffaaaebd);
            if (tab == 0 && pendingTexture != null) g.text(font, "Looks animated — choose its .mcmeta file", left, y + 114, 0xffcccccc);
            if (tab == 0 && pendingTexture == null && ImportedTextures.isImported(Identifier.tryParse(draft.model)))
                g.text(font, "Uses a custom model", left, y + 114, 0xffcccccc);
        }
        for (int i = 0; i < swatches.size(); i++) {
            var swatch = swatches.get(i);
            var color = NamePalette.resolve(NamePalette.COLORS.get(i));
            if (swatch.getMessage().getStyle().getColor() != color)
                swatch.setMessage(Component.literal("■").withStyle(style -> style.withColor(color)));
        }
        renderWidgets(g, mx, my, delta);
        if (modelField != null) modelField.drawSuggestions(g);
        if (variantField != null) variantField.drawSuggestions(g);
        if (!status.isEmpty()) g.text(font, status, left, y + h - 12, 0xffaaaebd);
        if (error != null && !error.isEmpty()) g.text(font, font.plainSubstrByWidth(error, contentWidth), left, y + h - 12, 0xffff8585);
    }
    @Override public boolean isPauseScreen() { return false; }
    boolean hasUnappliedEdits() { return pendingTexture != null || drafts.values().stream().anyMatch(d -> d.dirty[0] || d.dirty[1] || d.dirty[2] || d.dirty[3]); }
    void requestClose(Runnable close) {
        if (hasUnappliedEdits()) {
            ClientUi.setScreen(minecraft, new ConfirmScreen(discard -> {
                if (discard) close.run(); else ClientUi.setScreen(minecraft, this);
            }, Component.literal("Discard unapplied edits?"), Component.literal("Applied changes are already saved."),
                Component.literal("Discard edits"), Component.literal("Keep editing")));
        } else close.run();
    }
    @Override public void onClose() { if (importing) return; requestClose(() -> ClientUi.setScreen(minecraft, parent)); }
    private static final class Draft {
        String model, dye, start = "", end = "";
        NameDocument name;
        Identifier skin;
        String skinName = "", variant = "Default";
        final boolean[] dirty = new boolean[4];
        Draft(ItemStack stack) {
            var id = SkyBlockUuid.read(stack); var m = PaintBrushClient.models().get(id); model = m == null ? "" : m.toString();
            var c = PaintBrushClient.colors().getValue(id); dye = c == null ? "" : DyePresets.display(c);
            name = new NameDocument(PaintBrushClient.names().getStyle(id));
            skin = HelmetSkins.store() == null ? null : HelmetSkins.store().get(id);
            var choice = HelmetSkinCatalog.choice(skin);
            if (choice != null) { skinName = choice.skin().name(); variant = choice.variant() == null ? "Default" : choice.variant().name(); }
            else if (skin != null) skinName = "Previously imported skin";
        }
    }
    private final class InventoryPicker extends CompactScreen {
        private final List<ItemStack> contents = new ArrayList<>();
        private final List<Slot> slots = new ArrayList<>();
        private int px, py;
        InventoryPicker() { super(Component.literal("Choose item")); }
        @Override protected void init() {
            updateViewport(); clearWidgets(); contents.clear(); slots.clear();
            px = (viewWidth - 260) / 2; py = (viewHeight - 204) / 2;
            if (minecraft.player != null) {
                var inventory = minecraft.player.getInventory();
                for (int i = 9; i < 36; i++) contents.add(inventory.getItem(i).copy());
                for (int i = 0; i < 9; i++) contents.add(inventory.getItem(i).copy());
                for (var slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) contents.add(minecraft.player.getItemBySlot(slot).copy());
            } else {
                for (int i = 0; i < 36; i++) contents.add(fixtures != null && i < fixtures.size() ? fixtures.get(i).copy() : ItemStack.EMPTY);
            }
            for (int i = 0; i < contents.size(); i++) {
                var stack = contents.get(i);
                int sx = px + 13 + i % 9 * 26;
                int sy = py + 32 + i / 9 * 26 + (i >= 27 ? 7 : 0) + (i >= 36 ? 7 : 0);
                var b = addRenderableWidget(new EditorButton(stack.getHoverName().getString(), sx, sy, 24, () -> select(stack), () -> false));
                b.setMessage(Component.empty()); b.active = SkyBlockUuid.read(stack) != null;
                slots.add(new Slot(stack, sx, sy, b.active));
            }
            addRenderableWidget(new EditorButton("Back", px + 196, py + 7, 50, this::onClose, () -> false));
        }
        @Override protected void renderContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            g.fill(0, 0, viewWidth, viewHeight, 0x99000000); EditorTheme.panel(g, px, py, 260, 204);
            g.text(font, "Choose item", px + 13, py + 12, 0xff55ffff);
            renderWidgets(g, mx, my, delta);
            for (var slot : slots) {
                g.item(slot.stack, slot.x + 4, slot.y + 2);
                if (!slot.enabled) g.fill(slot.x, slot.y, slot.x + 24, slot.y + 20, 0x8820232e);
                if (!slot.stack.isEmpty() && mx >= slot.x && mx < slot.x + 24 && my >= slot.y && my < slot.y + 20) {
                    String label = slot.enabled ? slot.stack.getHoverName().getString() : "This item cannot be customized";
                    g.text(font, font.plainSubstrByWidth(label, 234), px + 13, py + 186, -1);
                }
            }
        }
        @Override public void onClose() { ClientUi.setScreen(minecraft, PaintBrushScreen.this); }
        @Override public boolean isPauseScreen() { return false; }
        private record Slot(ItemStack stack, int x, int y, boolean enabled) {}
    }
}
