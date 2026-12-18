package org.lts.callout.gui;

import org.lts.callout.CalloutConfig;
import org.lts.callout.MinecraftScreenAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class CalloutConfigScreen extends Screen {
    private static final int INK = 0xFF111114;
    private static final int PAPER = 0xFFF1F1EF;
    private static final int MUTED = 0xFFBABAB8;
    private static final int STATUS_ON = 0xFF8FD7A8;
    private static final int STATUS_OFF = 0xFFB9B9B7;
    private static final int FIELD_HEIGHT = 20;
    private final List<Caption> captions = new ArrayList<>();
    private record Caption(int x, int y, String key) {}
    private int section;
    private int left, area;
    private final Screen parent;
    private final CalloutConfig config;
    private final List<TriggerRow> triggerRows = new ArrayList<>();
    private int triggerPage;
    private String validationError = "";


    private Button enabledButton;
    private Button caseButton;
    private Button ownButton;
    private Button persistButton;
    private Button clearScopeButton;
    private Button saveButton;
    private Button cancelButton;
    private EditBox nicknameWord;
    private EditBox nicknameSound;
    private EditBox nicknameVolume;
    private EditBox nicknamePitch;
    private EditBox maxPings;
    private EditBox contextBefore;
    private EditBox contextAfter;

    public CalloutConfigScreen(Screen parent) {
        super(Component.translatable("callout.screen.title"));
        this.parent = parent;
        this.config = CalloutConfig.currentCopy();
    }

    private CalloutConfigScreen(Screen parent, CalloutConfig config, int triggerPage, int section) {
        super(Component.translatable("callout.screen.title"));
        this.parent = parent;
        this.config = config;
        this.triggerPage = Math.max(0, triggerPage);
        this.section = section;
    }

    @Override
    protected void init() {
        if (saveButton != null) collectCurrentValues();
        captions.clear();
        triggerRows.clear();
        nicknameWord = nicknameSound = nicknameVolume = nicknamePitch = maxPings = contextBefore = contextAfter = null;
        area = Math.min(500, this.width - 24);
        left = (this.width - area) / 2;
        int third = (area - 8) / 3;
        String[] tabs = {"callout.tab.alerts", "callout.section.history", "callout.tab.triggers"};
        for (int i = 0; i < tabs.length; i++) {
            int index = i;
            Button tab = button(Component.translatable(tabs[i]), left + i * (third + 4), 29,
                    i == 2 ? area - 2 * (third + 4) : third, b -> {
                if (!commitPage()) return;
                section = index;
                reopen();
            });
            tab.active = section != i;
        }
        int half = (area - 6) / 2, right = left + half + 6;
        if (section == 0) {
            enabledButton = button(enabledLabel(), left, 63, area, b -> {
                config.enabled = !config.enabled; b.setMessage(enabledLabel());
            });
            caseButton = button(caseLabel(), left, 89, area, b -> {
                config.caseSensitive = !config.caseSensitive; b.setMessage(caseLabel()); validateAllInputs();
            });
            ownButton = button(ownLabel(), left, 115, area, b -> {
                config.pingOwnMessages = !config.pingOwnMessages; b.setMessage(ownLabel());
            });
        } else if (section == 1) {
            maxPings = labeled(left, 69, third, Integer.toString(config.maxPingHistory), "callout.hint.max_pings");
            contextBefore = labeled(left + third + 4, 69, third, Integer.toString(config.contextBefore), "callout.hint.context_before");
            contextAfter = labeled(left + 2 * (third + 4), 69, area - 2 * (third + 4), Integer.toString(config.contextAfter), "callout.hint.context_after");
            persistButton = button(persistLabel(), left, 101, area, b -> {
                config.persistHistory = !config.persistHistory; b.setMessage(persistLabel());
            });
            clearScopeButton = button(clearScopeLabel(), left, 127, area, b -> {
                config.clearHistoryOnScopeChange = !config.clearHistoryOnScopeChange; b.setMessage(clearScopeLabel());
            });
        } else {
            triggerPage = Math.max(0, Math.min(triggerPage, config.triggers.size()));
            boolean main = triggerPage == 0;
            CalloutConfig.Trigger trigger = main ? config.nickname : config.triggers.get(triggerPage - 1);
            int addWidth = Math.min(82, area / 4);
            triggerNavigation("<", "callout.triggers.previous", left, !main, -1);
            triggerNavigation(">", "callout.triggers.next", left + 25, triggerPage < config.triggers.size(), 1);
            button(Component.translatable("callout.button.add_trigger"), left + area - 2 * addWidth - 4, 54, addWidth, b -> {
                if (!commitPage()) return;
                config.triggers.add(new CalloutConfig.Trigger("", "minecraft:block.note_block.pling", 1.0F, 1.0F));
                triggerPage = config.triggers.size(); reopen();
            });
            Button remove = button(Component.translatable("callout.button.remove"), left + area - addWidth, 54, addWidth, b -> {
                if (triggerPage > 0) { config.triggers.remove(triggerPage - 1); triggerPage--; reopen(); }
            });
            remove.active = !main;
            EditBox word = labeled(left, 91, half, trigger.word, "callout.field.word");
            Button mode = addRenderableWidget(regexButton(right, 91, half, trigger));
            captions.add(new Caption(right, 80, "callout.field.match_mode"));
            EditBox sound = labeled(left, 124, area, trigger.sound, "callout.field.sound");
            EditBox vol = labeled(left, 157, half, Float.toString(trigger.volume), "callout.field.volume");
            EditBox pitch = labeled(right, 157, half, Float.toString(trigger.pitch), "callout.field.pitch");
            if (main) { nicknameWord = word; nicknameSound = sound; nicknameVolume = vol; nicknamePitch = pitch; }
            else triggerRows.add(new TriggerRow(triggerPage - 1, trigger, word, mode, sound, vol, pitch, remove));
        }
        int y = height - 25;
        cancelButton = button(Component.translatable("callout.button.cancel"), left, y, half, b -> closeScreen());
        saveButton = button(Component.translatable("callout.button.save"), right, y, area - half - 6, b -> saveAndClose());
        validateAllInputs();
    }

    private EditBox labeled(int x, int y, int width, String value, String key) {
        captions.add(new Caption(x, y - 11, key));
        EditBox field = addField(x, y, width, value, key);
        field.setResponder(text -> validateAllInputs());
        return field;
    }

    private Button button(Component label, int x, int y, int width, Button.OnPress action) {
        return addRenderableWidget(toggleButton(x, y, width, label, action));
    }

    private boolean commitPage() {
        if (!validateAllInputs()) return false;
        collectCurrentValues();
        return true;
    }

    private void triggerNavigation(String glyph, String label, int x, boolean available, int offset) {
        Component name = Component.translatable(label);
        Button control = Button.builder(Component.literal(glyph), b -> navigate(offset))
                .bounds(x, 54, 22, FIELD_HEIGHT)
                .createNarration(fallback -> Component.translatable("gui.narrate.button", name))
                .tooltip(Tooltip.create(name))
                .build();
        control.active = available;
        addRenderableWidget(control);
    }

    private void navigate(int offset) {
        if (commitPage()) { triggerPage += offset; reopen(); }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, INK);
        graphics.text(font, this.title, left, 11, PAPER);
        int third = (area - 8) / 3;
        int tabX = left + section * (third + 4);
        graphics.fill(tabX, 50, section == 2 ? left + area : tabX + third, 52, PAPER);
        for (Caption c : captions) graphics.text(font, Component.translatable(c.key()), c.x(), c.y(), MUTED);
        if (section == 2) {
            String title = (triggerPage == 0 ? Component.translatable("callout.section.main_trigger")
                    : Component.literal("#" + triggerPage + " / " + config.triggers.size())).getString();
            graphics.text(font, font.plainSubstrByWidth(title, area - 56 - 2 * Math.min(82, area / 4)), left + 52, 60, PAPER);
        }
        if (!validationError.isBlank())
            graphics.text(font, font.plainSubstrByWidth(validationError, area), left, height - 39, 0xFFFFA197);
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    @Override
    public void onClose() {
        closeScreen();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (saveButton != null && saveButton.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (cancelButton != null && cancelButton.mouseClicked(event, doubleClick)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            closeScreen();
            return true;
        }
        return super.keyPressed(event);
    }

    private EditBox addField(int x, int y, int width, String value, String hintKey) {
        Component hint = Component.translatable(hintKey);
        EditBox field = new EditBox(this.font, x, y, width, FIELD_HEIGHT, hint);
        field.setValue(value == null ? "" : value);
        field.setMaxLength(256);
        field.setHint(hint);
        return addRenderableWidget(field);
    }

    private Button toggleButton(int x, int y, int width, Component label, Button.OnPress onPress) {
        return Button.builder(label, onPress).bounds(x, y, width, FIELD_HEIGHT).build();
    }

    private Button regexButton(int x, int y, int width, CalloutConfig.Trigger trigger) {
        return Button.builder(regexLabel(trigger), button -> {
                    trigger.regex = !trigger.regex;
                    button.setMessage(regexLabel(trigger));
                    validateAllInputs();
                })
                .bounds(x, y, width, FIELD_HEIGHT)
                .build();
    }

    private Component enabledLabel() {
        return Component.translatable("callout.option.enabled", onOff(config.enabled));
    }

    private Component caseLabel() {
        return Component.translatable("callout.option.case_sensitive", onOff(config.caseSensitive));
    }

    private Component ownLabel() {
        return Component.translatable("callout.option.own_messages", onOff(config.pingOwnMessages));
    }

    private Component persistLabel() {
        return Component.translatable("callout.option.persist_history", onOff(config.persistHistory));
    }

    private Component clearScopeLabel() {
        return Component.translatable("callout.option.clear_on_scope_change", onOff(config.clearHistoryOnScopeChange));
    }

    private static Component onOff(boolean value) {
        return Component.translatable(value ? "callout.state.on" : "callout.state.off")
                .withStyle(style -> style.withColor(value ? STATUS_ON : STATUS_OFF));
    }

    private void saveAndClose() {
        if (!validateAllInputs()) {
            return;
        }
        collectCurrentValues();
        for (int i = 0; i <= config.triggers.size(); i++) {
            CalloutConfig.Trigger rule = i == 0 ? config.nickname : config.triggers.get(i - 1);
            if (rule.regex && rule.word != null && !rule.word.isBlank() && !isValidRegex(rule.word)) {
                section = 2;
                triggerPage = i;
                reopen();
                return;
            }
        }
        config.triggers.removeIf(trigger -> trigger.word == null || trigger.word.isBlank());

        if (CalloutConfig.save(config)) {
            closeScreen();
        } else {
            validationError = Component.translatable("callout.error.save_failed").getString();
        }
    }

    private void collectCurrentValues() {
        if (nicknameWord != null) {
            config.nickname.word = nicknameWord.getValue();
            config.nickname.sound = nicknameSound.getValue();
            config.nickname.volume = parseFloat(nicknameVolume.getValue(), 1.0F);
            config.nickname.pitch = parseFloat(nicknamePitch.getValue(), 1.0F);
        }
        if (maxPings != null) {
            config.maxPingHistory = parseInt(maxPings.getValue(), config.maxPingHistory);
            config.contextBefore = parseInt(contextBefore.getValue(), config.contextBefore);
            config.contextAfter = parseInt(contextAfter.getValue(), config.contextAfter);
        }

        for (TriggerRow row : triggerRows) {
            if (row.index >= 0 && row.index < config.triggers.size()) {
                CalloutConfig.Trigger trigger = config.triggers.get(row.index);
                trigger.word = row.word.getValue().trim();
                trigger.sound = row.sound.getValue();
                trigger.volume = parseFloat(row.volume.getValue(), 1.0F);
                trigger.pitch = parseFloat(row.pitch.getValue(), 1.0F);
                trigger.regex = row.trigger.regex;
            }
        }
    }

    private void reopen() {
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(new CalloutConfigScreen(parent, config, triggerPage, section));
        }
    }

    private void closeScreen() {
        if (this.minecraft != null) {
            if (parent != null) this.minecraft.setScreenAndShow(parent);
            else MinecraftScreenAccess.closeScreen(this.minecraft);
        }
    }

    private boolean validateAllRegex() {
        validationError = "";
        if (nicknameWord != null) {
            config.nickname.word = nicknameWord.getValue();
        }
        for (TriggerRow row : triggerRows) {
            row.trigger.word = row.word.getValue().trim();
        }
        boolean valid = validateRegex(config.nickname, nicknameWord);
        for (TriggerRow row : triggerRows) {
            valid &= validateRegex(row.trigger, row.word);
        }
        return valid;
    }

    private boolean validateAllInputs() {
        boolean valid = validateAllRegex();
        valid &= validateIntField(maxPings, 1, 1000, "callout.error.max_pings");
        valid &= validateIntField(contextBefore, 0, 20, "callout.error.context");
        valid &= validateIntField(contextAfter, 0, 20, "callout.error.context");
        valid &= validateFloatField(nicknameVolume, 0.0F, 4.0F, "callout.error.volume");
        valid &= validateFloatField(nicknamePitch, 0.5F, 2.0F, "callout.error.pitch");
        for (TriggerRow row : triggerRows) {
            valid &= validateFloatField(row.volume, 0.0F, 4.0F, "callout.error.volume");
            valid &= validateFloatField(row.pitch, 0.5F, 2.0F, "callout.error.pitch");
        }
        if (saveButton != null) {
            saveButton.active = valid;
        }
        return valid;
    }

    private boolean validateIntField(EditBox field, int min, int max, String errorKey) {
        if (field == null) return true;
        try {
            int value = Integer.parseInt(field.getValue().trim());
            if (value >= min && value <= max) {
                field.setTextColor(0xFFE0E0E0);
                return true;
            }
        } catch (NumberFormatException ignored) {
        }
        field.setTextColor(0xFFFF5555);
        if (validationError.isBlank()) {
            validationError = Component.translatable(errorKey).getString();
        }
        return false;
    }

    private boolean validateFloatField(EditBox field, float min, float max, String errorKey) {
        if (field == null) return true;
        try {
            float value = Float.parseFloat(field.getValue().trim());
            if (Float.isFinite(value) && value >= min && value <= max) {
                field.setTextColor(0xFFE0E0E0);
                return true;
            }
        } catch (NumberFormatException ignored) {
        }
        field.setTextColor(0xFFFF5555);
        if (validationError.isBlank()) {
            validationError = Component.translatable(errorKey).getString();
        }
        return false;
    }

    private boolean validateRegex(CalloutConfig.Trigger trigger, EditBox field) {
        if (trigger == null || field == null || !trigger.regex || field.getValue().isBlank()) {
            if (field != null) {
                field.setTextColor(0xFFE0E0E0);
            }
            return true;
        }
        if (isValidRegex(field.getValue())) {
            field.setTextColor(0xFFE0E0E0);
            return true;
        }
        field.setTextColor(0xFFFF5555);
        validationError = Component.translatable("callout.error.invalid_regex", field.getValue()).getString();
        return false;
    }

    private boolean isValidRegex(String value) {
        int flags = config.caseSensitive ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        try {
            Pattern.compile(value, flags);
            return true;
        } catch (PatternSyntaxException exception) {
            return false;
        }
    }

    private static float parseFloat(String value, float fallback) {
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static Component regexLabel(CalloutConfig.Trigger trigger) {
        return Component.translatable(trigger.regex ? "callout.match.regex" : "callout.match.text");
    }

    private record TriggerRow(int index, CalloutConfig.Trigger trigger, EditBox word, Button regex, EditBox sound, EditBox volume, EditBox pitch, Button remove) {
    }
}
