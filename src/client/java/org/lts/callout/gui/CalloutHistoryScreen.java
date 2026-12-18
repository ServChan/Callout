package org.lts.callout.gui;

import org.lts.callout.CalloutHistory;
import org.lts.callout.CalloutConfig;
import org.lts.callout.MinecraftScreenAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CalloutHistoryScreen extends Screen {
    private static final int CARD_TOP = 72;
    private final java.util.Map<CalloutHistory.PingEntry,Integer> lineOffsets = new java.util.IdentityHashMap<>();
    private int cardHeight() { return Math.max(65, Math.min(165, height - CARD_TOP - 39)); }
    private int rowsFit() { return Math.max(1, (cardHeight() - 42) / 12); }
    private int bodyLeft() { return Math.max(12, (width - 640) / 2); }
    private int bodyWidth() { return width - 2 * bodyLeft(); }

    private static final int CARD_GAP = 10;

    private int page;
    private Button previousButton;
    private Button nextButton;
    private EditBox searchBox;
    private Button sortButton;
    private Button scopeButton;
    private Button clearButton;
    private Button closeButton;
    private long clearConfirmationUntil;
    private boolean newestFirst = true;
    private int scopeIndex;
    private List<CalloutHistory.PingEntry> cachedFilteredEntries;

    private String toastText;
    private int toastX;
    private int toastY;
    private long toastExpiration;

    public CalloutHistoryScreen() {
        super(Component.translatable("callout.history.title"));
    }

    @Override
    protected void init() {
        String oldQuery = searchBox == null ? "" : searchBox.getValue();
        int topBarY = 27, left = bodyLeft(), area = bodyWidth();
        int sortW = Math.min(100, area / 4), scopeW = Math.min(160, area / 3);
        int sortX = left + area - sortW, searchX = left + scopeW + 4;
        searchBox = addRenderableWidget(new EditBox(this.font, searchX, topBarY, sortX - searchX - 4, 20, Component.translatable("callout.history.search_hint")));
        searchBox.setHint(Component.translatable("callout.history.search_hint"));
        searchBox.setResponder(text -> {
            page = 0;
            updateButtons();
        });

        searchBox.setValue(oldQuery);
        sortButton = addRenderableWidget(Button.builder(sortLabel(), button -> {
            newestFirst = !newestFirst;
            button.setMessage(sortLabel());
            page = 0;
            updateButtons();
        }).bounds(sortX, topBarY, sortW, 20).build());

        scopeButton = addRenderableWidget(Button.builder(scopeLabel(), button -> {
            int count = availableScopes().size() + 1;
            scopeIndex = (scopeIndex + 1) % Math.max(1, count);
            button.setMessage(scopeLabel());
            page = 0;
            updateButtons();
        }).bounds(left, topBarY, scopeW, 20).build());

        int y = this.height - 28;
        int bw = (area - 12) / 4;
        previousButton = addRenderableWidget(Button.builder(Component.translatable("callout.history.previous"), button -> {
            page = Math.max(0, page - 1);
            updateButtons();
        }).bounds(left + 0 * (bw + 4), y, bw, 20).build());

        nextButton = addRenderableWidget(Button.builder(Component.translatable("callout.history.next"), button -> {
            page = Math.min(maxPage(), page + 1);
            updateButtons();
        }).bounds(left + 1 * (bw + 4), y, bw, 20).build());

        clearButton = addRenderableWidget(Button.builder(Component.translatable("callout.history.clear"), button -> {
            long now = System.currentTimeMillis();
            if (now <= clearConfirmationUntil) {
                CalloutHistory.clear();
                clearConfirmationUntil = 0L;
                button.setMessage(Component.translatable("callout.history.clear"));
                page = 0;
                updateButtons();
            } else {
                clearConfirmationUntil = now + 3000L;
                button.setMessage(Component.translatable("callout.history.clear_confirm"));
            }
        }).bounds(left + 2 * (bw + 4), y, bw, 20).build());

        closeButton = addRenderableWidget(Button.builder(Component.translatable("callout.button.close"), button -> closeScreen())
                .bounds(left + 3 * (bw + 4), y, bw, 20).build());

        updateButtons();
    }

    private Component sortLabel() {
        return Component.translatable(newestFirst ? "callout.history.sort.newest" : "callout.history.sort.oldest");
    }

    private Component scopeLabel() {
        String scope = selectedScope();
        return Component.translatable("callout.history.scope_filter", scope == null ? Component.translatable("callout.history.scope_all").getString() : scope);
    }

    private List<CalloutHistory.PingEntry> filteredEntries() {
        if (cachedFilteredEntries != null) {
            return cachedFilteredEntries;
        }

        List<CalloutHistory.PingEntry> all = CalloutHistory.entries();
        String query = searchBox != null ? searchBox.getValue().trim().toLowerCase(Locale.ROOT) : "";
        String selectedScope = selectedScope();
        List<CalloutHistory.PingEntry> result = new ArrayList<>();
        for (CalloutHistory.PingEntry entry : all) {
            if (selectedScope != null && !scopeOf(entry).equals(selectedScope)) {
                continue;
            }
            if (query.isEmpty() || matchesQuery(entry, query)) {
                result.add(entry);
            }
        }
        if (!newestFirst) {
            List<CalloutHistory.PingEntry> reversed = new ArrayList<>(result);
            Collections.reverse(reversed);
            cachedFilteredEntries = reversed;
            return reversed;
        }
        cachedFilteredEntries = result;
        return result;
    }

    private boolean matchesQuery(CalloutHistory.PingEntry entry, String query) {
        if (scopeOf(entry).toLowerCase(Locale.ROOT).contains(query)) return true;
        if (entry.sender != null && entry.sender.toLowerCase(Locale.ROOT).contains(query)) return true;
        if (entry.trigger != null && entry.trigger.toLowerCase(Locale.ROOT).contains(query)) return true;
        if (entry.pingLine != null && safeText(entry.pingLine.message()).toLowerCase(Locale.ROOT).contains(query)) return true;
        for (CalloutHistory.ChatLine line : safeLines(entry.before)) {
            if (safeText(line.message()).toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        for (CalloutHistory.ChatLine line : CalloutHistory.afterLines(entry)) {
            if (safeText(line.message()).toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        return false;
    }

    private List<String> availableScopes() {
        List<String> scopes = new ArrayList<>();
        for (CalloutHistory.PingEntry entry : CalloutHistory.entries()) {
            String scope = scopeOf(entry);
            if (!scopes.contains(scope)) {
                scopes.add(scope);
            }
        }
        Collections.sort(scopes);
        return scopes;
    }

    private String selectedScope() {
        List<String> scopes = availableScopes();
        if (scopeIndex <= 0 || scopes.isEmpty()) {
            return null;
        }
        if (scopeIndex > scopes.size()) {
            scopeIndex = 0;
            return null;
        }
        return scopes.get(scopeIndex - 1);
    }

    private String scopeOf(CalloutHistory.PingEntry entry) {
        if (entry == null || entry.scope == null || entry.scope.isBlank()) {
            return Component.translatable("callout.history.scope_unknown").getString();
        }
        return entry.scope;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (getChildAt(event.x(), event.y()).isPresent()) {
            return super.mouseClicked(event, doubleClick);
        }

        if (closeButton != null && closeButton.mouseClicked(event, doubleClick)) {
            return true;
        }

        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            List<CalloutHistory.PingEntry> entries = filteredEntries();
            int pageSize = pageSize();
            int start = page * pageSize;
            int end = Math.min(entries.size(), start + pageSize);
            int left = bodyLeft();
            int contentWidth = bodyWidth();
            int top = CARD_TOP;
            int y = top;

            for (int i = start; i < end; i++) {
                CalloutHistory.PingEntry entry = entries.get(i);
                int curX = left + 12;
                int headerY = y + 8;
                String idxStr = "#" + (i + 1);
                curX += this.font.width(idxStr) + 8 + this.font.width("В·") + 8 + this.font.width(safeText(entry.time)) + 8 + this.font.width("В·") + 8;
                String senderStr = trim(entry.sender == null ? "" : entry.sender, Math.max(25, bodyWidth() / 4));
                int senderWidth = this.font.width(senderStr);

                if (mouseX >= curX && mouseX <= curX + senderWidth && mouseY >= headerY && mouseY <= headerY + 10) {
                    if (entry.sender != null && !entry.sender.isBlank() && !entry.sender.equals(Component.translatable("callout.history.sender.system").getString())) {
                        this.minecraft.setScreenAndShow(new ChatScreen(whisperCommandFor(entry.sender), false));
                        return true;
                    }
                }

                int lineY = y + 26;
                for (DisplayLine line : visibleLines(entry)) {
                    if (mouseX >= left + 12 && mouseX <= left + contentWidth - 12 && mouseY >= lineY && mouseY <= lineY + 12) {
                        String msgText = safeText(line.line.message());
                        if (this.minecraft != null && this.minecraft.keyboardHandler != null) {
                            this.minecraft.keyboardHandler.setClipboard(msgText);
                            this.toastText = Component.translatable("callout.history.copied").getString();
                            this.toastX = (int) mouseX;
                            this.toastY = (int) mouseY - 12;
                            this.toastExpiration = System.currentTimeMillis() + 1500;
                            return true;
                        }
                    }
                    lineY += 12;
                }

                y += cardHeight() + CARD_GAP;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        if (clearButton != null && clearConfirmationUntil > 0L
                && System.currentTimeMillis() > clearConfirmationUntil) {
            clearConfirmationUntil = 0L;
            clearButton.setMessage(Component.translatable("callout.history.clear"));
        }
        graphics.fill(0, 0, this.width, this.height, 0xFF111114);
        graphics.text(this.font, this.title, bodyLeft(), 10, 0xFFF2F2F0);

        List<CalloutHistory.PingEntry> entries = filteredEntries();
        int total = entries.size();
        int left = bodyLeft();
        int contentWidth = bodyWidth();
        int top = CARD_TOP;

        Component countComponent = Component.translatable("callout.history.count", total,
                CalloutConfig.current().maxPingHistory, Math.min(page + 1, maxPage() + 1), maxPage() + 1);
        graphics.text(this.font, countComponent, left, 56, 0xFFB9B9B8);

        if (entries.isEmpty()) {
            graphics.fill(left, top, left + contentWidth, Math.min(this.height - 44, top + 96), 0xFF202022);
            graphics.centeredText(this.font, Component.translatable(CalloutHistory.entries().isEmpty() ? "callout.history.empty" : "callout.history.no_matches"), this.width / 2, Math.min(this.height - 52, top + 38), 0xFFD8DEE9);
            super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
            renderToast(graphics);
            return;
        }

        int pageSize = pageSize();
        int start = page * pageSize;
        int end = Math.min(entries.size(), start + pageSize);
        int y = top;
        for (int i = start; i < end; i++) {
            drawEntry(graphics, entries.get(i), left, y, contentWidth, i + 1);
            y += cardHeight() + CARD_GAP;
        }

        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
        renderToast(graphics);
    }

    private void renderToast(GuiGraphicsExtractor graphics) {
        if (toastText != null && System.currentTimeMillis() < toastExpiration) {
            int tw = this.font.width(toastText) + 8;
            graphics.fill(toastX - 4, toastY - 2, toastX + tw - 4, toastY + 10, 0xE0000000);
            graphics.outline(toastX - 4, toastY - 2, tw, 12, 0xFFE3E3DF);
            graphics.text(this.font, toastText, toastX, toastY, 0xFFE3E3DF);
        }
    }

    @Override
    public void onClose() {
        closeScreen();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {

        if (getFocused() != searchBox && (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN)
                && shiftContext(event.key() == InputConstants.KEY_UP ? -1 : 1, page * pageSize())) return true;
        if (event.key() == InputConstants.KEY_ESCAPE) {
            closeScreen();
            return true;
        }
        return super.keyPressed(event);
    }

    private void closeScreen() {
        if (this.minecraft != null) {
            MinecraftScreenAccess.closeScreen(this.minecraft);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && mouseX >= bodyLeft() && mouseX <= width - bodyLeft()
                && mouseY >= CARD_TOP && mouseY < height - 34) {
            int card = (int) (mouseY - CARD_TOP) / (cardHeight() + CARD_GAP);
            if (card < pageSize() && shiftContext(scrollY > 0 ? -1 : 1, page * pageSize() + card)) return true;
        }
        if (scrollY > 0) {
            if (page > 0) {
                page--;
                updateButtons();
                return true;
            }
        } else if (scrollY < 0) {
            if (page < maxPage()) {
                page++;
                updateButtons();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void drawEntry(GuiGraphicsExtractor graphics, CalloutHistory.PingEntry entry, int left, int top, int width, int index) {
        graphics.fill(left, top, left + width, top + cardHeight(), 0xFF202022);

        int curX = left + 12;
        int headerY = top + 8;

        String idxStr = "#" + index;
        graphics.text(this.font, idxStr, curX, headerY, 0xFFB8B8B6);
        curX += this.font.width(idxStr) + 8;

        graphics.text(this.font, "В·", curX, headerY, 0xFFADADAB);
        curX += this.font.width("В·") + 8;

        String timeText = safeText(entry.time);
        graphics.text(this.font, timeText, curX, headerY, 0xFFF8F8F2);
        curX += this.font.width(timeText) + 8;

        graphics.text(this.font, "В·", curX, headerY, 0xFFADADAB);
        curX += this.font.width("В·") + 8;

        String senderStr = trim(entry.sender == null ? "" : entry.sender, Math.max(25, bodyWidth() / 4));
        graphics.text(this.font, senderStr, curX, headerY, 0xFFE3E3DF);
        curX += this.font.width(senderStr) + 10;

        String modeText = entry.regex ? Component.translatable("callout.match.regex").getString() : Component.translatable("callout.match.text").getString();
        int modeW = this.font.width(modeText) + 8;
        int modeBg = 0xFF323234;
        int modeFg = 0xFFDADAD8;
        graphics.fill(curX, headerY - 2, curX + modeW, headerY + 10, modeBg);
        graphics.text(this.font, modeText, curX + 4, headerY, modeFg);
        curX += modeW + 8;

        String triggerText = entry.trigger == null || entry.trigger.isBlank() ? Component.translatable("callout.history.nickname_trigger").getString() : entry.trigger;
        triggerText = trim(triggerText, Math.max(0, left + width - curX - 19));
        int trigW = this.font.width(triggerText) + 8;
        if (curX + trigW <= left + width - 8) {
            graphics.fill(curX, headerY - 2, curX + trigW, headerY + 10, 0xFF323234);
            graphics.text(this.font, triggerText, curX + 4, headerY, 0xFFE1E1DF);
            curX += trigW + 8;
        }

        String scopeText = trim(scopeOf(entry), Math.max(40, left + width - curX - 12));
        int scopeW = this.font.width(scopeText) + 8;
        if (curX + scopeW < left + width - 8) {
            graphics.fill(curX, headerY - 2, curX + scopeW, headerY + 10, 0xFF323234);
            graphics.text(this.font, scopeText, curX + 4, headerY, 0xFFCACAC8);
        }

        graphics.fill(left + 8, top + 22, left + width - 8, top + 23, 0xFF404043);

        int lineY = top + 26;
        for (DisplayLine line : visibleLines(entry)) {
            if (line.ping) {
                graphics.fill(left + 5, lineY - 1, left + width - 5, lineY + 11, 0xFF383428);
                graphics.fill(left + 4, lineY - 1, left + 7, lineY + 11, 0xFFFFDA87);
            }
            int color = line.ping ? 0xFFFFDA87 : 0xFFC2C2C0;
            String prefix = line.ping ? "> " : "  ";
            Component text = Component.literal(prefix + "[" + safeText(line.line.time()) + "] " + safeText(line.line.message()));
            graphics.text(this.font, trim(text.getString(), width - 26), left + 12, lineY, color);
            lineY += 12;
        }
        List<DisplayLine> all = displayLines(entry);
        if (all.size() > rowsFit()) {
            int offset = visibleOffset(entry, all);
            graphics.text(font, (offset + 1) + "вЂ“" + Math.min(all.size(), offset + rowsFit()) + " / " + all.size() + "  в†‘ в†“",
                    left + 12, top + cardHeight() - 12, 0xFFBCBCBA);
        }
    }

    private int visibleOffset(CalloutHistory.PingEntry entry, List<DisplayLine> lines) {
        int first = Math.max(0, safeLines(entry.before).size() - rowsFit() / 2);
        return Math.max(0, Math.min(Math.max(0, lines.size() - rowsFit()), first + lineOffsets.getOrDefault(entry, 0)));
    }

    private List<DisplayLine> visibleLines(CalloutHistory.PingEntry entry) {
        List<DisplayLine> all = displayLines(entry);
        int first = visibleOffset(entry, all);
        return all.subList(first, Math.min(all.size(), first + rowsFit()));
    }

    private boolean shiftContext(int direction, int position) {
        List<CalloutHistory.PingEntry> all = filteredEntries();
        if (position < 0 || position >= all.size()) return false;
        CalloutHistory.PingEntry entry = all.get(position);
        List<DisplayLine> lines = displayLines(entry);
        int offset = visibleOffset(entry, lines);
        if ((direction < 0 && offset == 0) || (direction > 0 && offset >= lines.size() - rowsFit())) return false;
        lineOffsets.put(entry, offset + direction - Math.max(0, safeLines(entry.before).size() - rowsFit() / 2));
        return true;
    }

    private List<DisplayLine> displayLines(CalloutHistory.PingEntry entry) {
        List<DisplayLine> lines = new ArrayList<>();
        for (CalloutHistory.ChatLine line : safeLines(entry.before)) {
            lines.add(new DisplayLine(line, false));
        }
        if (entry.pingLine != null) {
            lines.add(new DisplayLine(entry.pingLine, true));
        }
        for (CalloutHistory.ChatLine line : CalloutHistory.afterLines(entry)) {
            lines.add(new DisplayLine(line, false));
        }
        return lines;
    }

    private String trim(String value, int pixelWidth) {
        String safeValue = safeText(value);
        int ellipsisWidth = this.font.width("...");
        if (pixelWidth <= ellipsisWidth) {
            return "";
        }
        return this.font.width(safeValue) <= pixelWidth ? safeValue : this.font.plainSubstrByWidth(safeValue, pixelWidth - ellipsisWidth) + "...";
    }

    private static String safeText(String value) {
        return value == null ? "" : value;
    }

    private static String whisperCommandFor(String sender) {
        String template = CalloutConfig.current().whisperCommand;
        if (template == null || template.isBlank() || !template.contains("%s")) {
            template = "/msg %s ";
        }
        return template.replace("%s", sender);
    }

    private static List<CalloutHistory.ChatLine> safeLines(List<CalloutHistory.ChatLine> lines) {
        return lines == null ? List.of() : lines;
    }

    private int pageSize() {
        return Math.max(1, (this.height - CARD_TOP - 32 + CARD_GAP) / (cardHeight() + CARD_GAP));
    }

    private int maxPage() {
        int size = filteredEntries().size();
        return Math.max(0, (size - 1) / pageSize());
    }

    private void updateButtons() {
        lineOffsets.clear();
        cachedFilteredEntries = null;
        int maxPage = maxPage();
        page = Math.min(page, maxPage);
        if (previousButton != null) {
            previousButton.active = page > 0;
        }
        if (nextButton != null) {
            nextButton.active = page < maxPage;
        }
        if (scopeButton != null) {
            scopeButton.setMessage(scopeLabel());
        }
    }

    private record DisplayLine(CalloutHistory.ChatLine line, boolean ping) {
    }
}
