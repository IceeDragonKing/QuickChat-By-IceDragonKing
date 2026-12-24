package ru.quickchat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class QuickChatScreen extends Screen {
    private static final int HEADER_TOP = 18;
    private static final int CONTENT_TOP = 68;
    private static final int CARD_HEADER = 36;
    private static final int MESSAGE_HEIGHT = 34;
    private static final int ADD_HEIGHT = 28;
    private static final int FOOTER_HEIGHT = 34;

    private static class BindWidgets {
        final List<TextFieldWidget> fields = new ArrayList<>();
        final List<ButtonWidget> removeMessageButtons = new ArrayList<>();
        ButtonWidget keyButton;
        ButtonWidget removeBindButton;
        ButtonWidget addMessageButton;
        int y;
        int height;
    }

    private final List<BindWidgets> bindWidgets = new ArrayList<>();
    private boolean waitingForKey = false;
    private int waitingSlot = -1;
    private int scrollOffset = 0;

    public QuickChatScreen() {
        super(Text.literal("QuickChat"));
    }

    private int panelWidth() { return Math.min(460, width - 24); }
    private int panelLeft() { return (width - panelWidth()) / 2; }
    private int panelTop() { return Math.max(8, (height - 396) / 2); }
    private int panelBottom() { return Math.min(height - 8, panelTop() + 396); }
    private int cardLeft() { return panelLeft() + 16; }
    private int cardRight() { return panelLeft() + panelWidth() - 16; }
    private int fieldX() { return cardLeft() + 22; }
    private int fieldWidth() { return Math.max(70, panelWidth() - 112); }

    @Override
    protected void init() {
        bindWidgets.clear();
        int left = panelLeft();
        int right = panelLeft() + panelWidth();

        for (int i = 0; i < QuickChatClient.BINDS.size(); i++) {
            final int bindIndex = i;
            QuickChatClient.QuickBind bind = QuickChatClient.BINDS.get(i);
            if (bind.messages == null) bind.messages = new ArrayList<>();

            BindWidgets widgets = new BindWidgets();
            bindWidgets.add(widgets);

            widgets.keyButton = addDrawableChild(ButtonWidget.builder(
                    Text.literal("Клавиша: " + QuickChatClient.keyName(bind.keyCode)), button -> {
                        waitingForKey = true;
                        waitingSlot = bindIndex;
                        button.setMessage(Text.literal("Нажмите клавишу..."));
                    }).dimensions(right - 150, CONTENT_TOP, 122, 24).build());

            widgets.removeBindButton = addDrawableChild(ButtonWidget.builder(Text.literal("✕"), button -> {
                saveFields();
                QuickChatClient.BINDS.remove(bindIndex);
                if (QuickChatClient.BINDS.isEmpty()) QuickChatClient.BINDS.add(new QuickChatClient.QuickBind());
                QuickChatClient.saveConfig();
                client.setScreen(new QuickChatScreen());
            }).dimensions(right - 25, CONTENT_TOP, 22, 24).build());

            for (int j = 0; j < bind.messages.size(); j++) {
                final int messageIndex = j;
                TextFieldWidget field = new TextFieldWidget(textRenderer, fieldX(), CONTENT_TOP + CARD_HEADER,
                        fieldWidth(), 28, Text.literal("Сообщение"));
                field.setMaxLength(256);
                field.setPlaceholder(Text.literal("Введите сообщение..."));
                field.setText(bind.messages.get(j) == null ? "" : bind.messages.get(j));
                widgets.fields.add(addDrawableChild(field));

                ButtonWidget remove = addDrawableChild(ButtonWidget.builder(Text.literal("×"), button -> {
                    saveFields();
                    QuickChatClient.BINDS.get(bindIndex).messages.remove(messageIndex);
                    QuickChatClient.saveConfig();
                    client.setScreen(new QuickChatScreen());
                }).dimensions(right - 25, CONTENT_TOP + CARD_HEADER, 22, 28).build());
                widgets.removeMessageButtons.add(remove);
            }

            widgets.addMessageButton = addDrawableChild(ButtonWidget.builder(
                    Text.literal("Добавить сообщение"), button -> {
                        saveFields();
                        QuickChatClient.BINDS.get(bindIndex).messages.add("");
                        QuickChatClient.saveConfig();
                        client.setScreen(new QuickChatScreen());
                    }).dimensions(fieldX(), CONTENT_TOP + CARD_HEADER, fieldWidth() + 28, 28).build());

            widgets.height = CARD_HEADER + bind.messages.size() * MESSAGE_HEIGHT + ADD_HEIGHT;
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Новый бинд"), button -> {
            saveFields();
            QuickChatClient.BINDS.add(new QuickChatClient.QuickBind());
            QuickChatClient.saveConfig();
            client.setScreen(new QuickChatScreen());
        }).dimensions(left + 16, panelBottom() - 70, panelWidth() - 32, 30).build());

        addDrawableChild(ButtonWidget.builder(Text.empty(), button -> close())
                .dimensions(right - 42, panelTop() + 8, 26, 26).build());

        positionAll();
    }

    private int contentHeight() {
        int total = 0;
        for (BindWidgets widgets : bindWidgets) total += widgets.height + 12;
        return total;
    }

    private int visibleContentBottom() { return panelBottom() - 82; }

    private void positionAll() {
        int y = panelTop() + CONTENT_TOP - scrollOffset;
        int right = cardRight();
        for (BindWidgets widgets : bindWidgets) {
            widgets.y = y;
            widgets.keyButton.setX(right - 150);
            widgets.keyButton.setY(y + 5);
            widgets.removeBindButton.setX(right - 25);
            widgets.removeBindButton.setY(y + 5);

            int messageY = y + CARD_HEADER;
            for (int j = 0; j < widgets.fields.size(); j++) {
                int rowY = messageY + j * MESSAGE_HEIGHT;
                widgets.fields.get(j).setX(fieldX());
                widgets.fields.get(j).setY(rowY);
                widgets.fields.get(j).setWidth(fieldWidth());
                widgets.removeMessageButtons.get(j).setX(right - 25);
                widgets.removeMessageButtons.get(j).setY(rowY);
            }
            int addY = messageY + widgets.fields.size() * MESSAGE_HEIGHT;
            widgets.addMessageButton.setX(fieldX());
            widgets.addMessageButton.setY(addY);
            widgets.addMessageButton.setWidth(fieldWidth() + 28);
            y += widgets.height + 12;
        }
    }

    private void saveFields() {
        for (int i = 0; i < bindWidgets.size() && i < QuickChatClient.BINDS.size(); i++) {
            List<String> messages = new ArrayList<>();
            for (TextFieldWidget field : bindWidgets.get(i).fields) messages.add(field.getText());
            QuickChatClient.BINDS.get(i).messages = messages;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (waitingForKey) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                waitingForKey = false;
                waitingSlot = -1;
                client.setScreen(new QuickChatScreen());
                return true;
            }
            if (waitingSlot >= 0 && waitingSlot < QuickChatClient.BINDS.size()) {
                QuickChatClient.BINDS.get(waitingSlot).keyCode = keyCode;
                QuickChatClient.saveConfig();
            }
            waitingForKey = false;
            waitingSlot = -1;
            client.setScreen(new QuickChatScreen());
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int maxScroll = Math.max(0, contentHeight() - (visibleContentBottom() - CONTENT_TOP));
        if (verticalAmount < 0) scrollOffset = Math.min(maxScroll, scrollOffset + 28);
        else if (verticalAmount > 0) scrollOffset = Math.max(0, scrollOffset - 28);
        positionAll();
        return true;
    }

    @Override
    public void close() {
        saveFields();
        QuickChatClient.saveConfig();
        super.close();
    }



    private void drawCenteredPlain(DrawContext context, Text text, int centerX, int y, int color) {
        context.drawText(textRenderer, text, centerX - textRenderer.getWidth(text) / 2, y, color, false);
    }

    private void drawCenteredScaled(DrawContext context, Text text, int centerX, int y, int color, float scale) {
        context.getMatrices().push();
        context.getMatrices().translate(centerX, y, 0);
        context.getMatrices().scale(scale, scale, 1.0F);
        context.drawText(textRenderer, text, -textRenderer.getWidth(text) / 2, 0, color, false);
        context.getMatrices().pop();
    }

    private void drawSnowflake(DrawContext context, int cx, int cy, int color) {
        context.fill(cx - 2, cy - 15, cx + 2, cy + 15, color);
        context.fill(cx - 15, cy - 2, cx + 15, cy + 2, color);
        context.fill(cx - 11, cy - 11, cx - 7, cy - 7, color);
        context.fill(cx + 7, cy - 11, cx + 11, cy - 7, color);
        context.fill(cx - 11, cy + 7, cx - 7, cy + 11, color);
        context.fill(cx + 7, cy + 7, cx + 11, cy + 11, color);
        context.fill(cx - 8, cy - 13, cx - 4, cy - 9, color);
        context.fill(cx + 4, cy - 13, cx + 8, cy - 9, color);
        context.fill(cx - 8, cy + 9, cx - 4, cy + 13, color);
        context.fill(cx + 4, cy + 9, cx + 8, cy + 13, color);
    }

    private void drawTrashIcon(DrawContext context, int cx, int cy, int color) {
        context.fill(cx - 6, cy - 7, cx + 7, cy - 5, color);
        context.fill(cx - 3, cy - 9, cx + 4, cy - 7, color);
        context.fill(cx - 5, cy - 4, cx + 6, cy + 7, color);
        context.fill(cx - 3, cy + 1, cx - 1, cy + 5, 0xFF25202A);
        context.fill(cx + 1, cy + 1, cx + 3, cy + 5, 0xFF25202A);
    }

    private void drawCrossIcon(DrawContext context, int cx, int cy, int color) {
        // Symmetric 3px pixel-art X: five aligned blocks per diagonal.
        for (int step = 0; step < 5; step++) {
            int offset = -6 + step * 3;
            context.fill(cx + offset, cy + offset, cx + offset + 3, cy + offset + 3, color);
            context.fill(cx + offset, cy - offset - 2, cx + offset + 3, cy - offset + 1, color);
        }
    }

    private void drawCloseButton(DrawContext context, int x, int y, boolean hovered) {
        int border = hovered ? 0xFF36C8F4 : 0xFF485363;
        int face = hovered ? 0xFF243746 : 0xFF202631;
        int cross = hovered ? 0xFFFFFFFF : 0xFFE1E7F0;

        context.fill(x - 1, y - 1, x + 27, y + 27, 0xFF08090D);
        context.fill(x, y, x + 26, y + 26, border);
        context.fill(x + 2, y + 2, x + 24, y + 24, face);
        context.fill(x + 4, y + 4, x + 22, y + 22, 0xFF292B33);

        // Two clean stepped diagonals form a crisp Minecraft-style X.
        int[][] pixels = {
                {7, 6}, {9, 8}, {11, 10}, {13, 12}, {15, 14},
                {15, 6}, {13, 8}, {11, 10}, {9, 12}, {7, 14}
        };
        for (int[] pixel : pixels) {
            context.fill(x + pixel[0], y + pixel[1],
                    x + pixel[0] + 3, y + pixel[1] + 3, cross);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int left = panelLeft();
        int right = left + panelWidth();
        int top = panelTop();
        int bottom = panelBottom();

        context.fill(left - 3, top - 3, right + 3, bottom + 3, 0xFF080B12);
        context.fill(left - 2, top - 2, right + 2, bottom + 2, 0xFF343C4B);
        context.fill(left, top, right, bottom, 0xFF11141B);
        context.fill(left + 3, top + 3, right - 3, bottom - 3, 0xFF191D26);

        // Header and cyan snowflake logo.
        context.fill(left + 2, top + 2, right - 2, top + 58, 0xFF171B24);
        context.fill(left + 2, top + 58, right - 2, top + 60, 0xFF0B0D12);
        drawSnowflake(context, left + 42, top + 31, 0xFF20B9E8);
        context.drawText(textRenderer, Text.literal("Quick"), left + 80, top + 12, 0xFFF2F4F8, true);
        int quickWidth = textRenderer.getWidth("Quick");
        context.drawText(textRenderer, Text.literal("Chat"), left + 80 + quickWidth, top + 12, 0xFF20B9E8, true);
        context.drawText(textRenderer, Text.literal("Настройка быстрых сообщений"), left + 80, top + 34,
                0xFFAEB6C7, false);

        // Bind cards and recessed message fields.
        for (int i = 0; i < bindWidgets.size(); i++) {
            BindWidgets widgets = bindWidgets.get(i);
            int y = widgets.y;
            int cardBottom = y + widgets.height - 2;
            if (cardBottom < top + CONTENT_TOP || y > visibleContentBottom()) continue;
            int x1 = cardLeft();
            int x2 = cardRight();

            context.fill(x1 - 1, y - 1, x2 + 1, cardBottom + 1, 0xFF10131A);
            context.fill(x1, y, x2, cardBottom, 0xFF303744);
            context.fill(x1 + 2, y + 2, x2 - 2, cardBottom - 2, 0xFF1D222C);
            context.fill(x1 + 2, y + 3, x1 + 7, cardBottom - 3, 0xFF20B9E8);
            context.fill(x1 + 8, y + 3, x2 - 3, y + CARD_HEADER - 3, 0xFF202530);
            context.drawText(textRenderer, Text.literal("Бинд " + (i + 1)), x1 + 18, y + 10,
                    0xFFF0F2F7, true);

            for (int j = 0; j < widgets.fields.size(); j++) {
                int rowY = y + CARD_HEADER + j * MESSAGE_HEIGHT;
                int slotLeft = fieldX() - 3;
                int slotRight = x2 - 8;
                context.fill(slotLeft, rowY - 2, slotRight, rowY + 29, 0xFF11151D);
                context.fill(slotLeft + 1, rowY - 1, slotRight - 1, rowY + 28, 0xFF343B49);
                context.fill(slotLeft + 2, rowY, slotRight - 2, rowY + 27, 0xFF171B23);
            }

            int addY = y + CARD_HEADER + widgets.fields.size() * MESSAGE_HEIGHT;
            context.fill(fieldX() - 3, addY - 2, x2 - 8, addY + 29, 0xFF11151D);
            context.fill(fieldX() - 2, addY - 1, x2 - 9, addY + 28, 0xFF3B4352);
            context.fill(fieldX() - 1, addY, x2 - 10, addY + 27, 0xFF1B2029);
        }

        // Footer.
        context.fill(left + 12, bottom - 42, right - 12, bottom - 41, 0xFF343B48);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("ⓘ  Нажмите " + QuickChatClient.getOpenMenuKeyName() + ", чтобы открыть меню"),
                width / 2, bottom - 25, 0xFFAAB3C4);

        super.render(context, mouseX, mouseY, delta);

        // Custom buttons, painted over the vanilla widget surfaces.
        for (int i = 0; i < bindWidgets.size(); i++) {
            BindWidgets widgets = bindWidgets.get(i);
            int keyX = widgets.keyButton.getX();
            int keyY = widgets.keyButton.getY();
            context.fill(keyX - 1, keyY - 1, keyX + widgets.keyButton.getWidth() + 1,
                    keyY + widgets.keyButton.getHeight() + 1, 0xFF20B9E8);
            context.fill(keyX + 2, keyY + 2, keyX + widgets.keyButton.getWidth() - 2,
                    keyY + widgets.keyButton.getHeight() - 2, 0xFF1A202A);
            String keyLabel = QuickChatClient.keyName(QuickChatClient.BINDS.get(i).keyCode);
            drawCenteredScaled(context, Text.literal("КЛАВИША"), keyX + widgets.keyButton.getWidth() / 2,
                    keyY + 3, 0xFF9AA7B8, 0.72F);
            drawCenteredScaled(context, Text.literal(keyLabel), keyX + widgets.keyButton.getWidth() / 2,
                    keyY + 12, 0xFF35D2F5, 0.88F);

            int delX = widgets.removeBindButton.getX();
            int delY = widgets.removeBindButton.getY();
            context.fill(delX - 1, delY - 1, delX + 23, delY + 25, 0xFF713D4B);
            context.fill(delX + 2, delY + 2, delX + 20, delY + 22, 0xFF25202A);
            drawTrashIcon(context, delX + 11, delY + 12, 0xFFFF687A);

            int addX = widgets.addMessageButton.getX();
            int addY = widgets.addMessageButton.getY();
            context.fill(addX - 1, addY - 1, addX + widgets.addMessageButton.getWidth() + 1,
                    addY + widgets.addMessageButton.getHeight() + 1, 0xFF3B4352);
            context.fill(addX + 2, addY + 2, addX + widgets.addMessageButton.getWidth() - 2,
                    addY + widgets.addMessageButton.getHeight() - 2, 0xFF1B2029);
            drawCenteredScaled(context, Text.literal("+  Добавить сообщение"),
                    addX + widgets.addMessageButton.getWidth() / 2, addY + 10, 0xFF35D2F5, 0.82F);

            for (ButtonWidget remove : widgets.removeMessageButtons) {
                int rx = remove.getX();
                int ry = remove.getY();
                context.fill(rx - 1, ry - 1, rx + 23, ry + 29, 0xFF3B4352);
                context.fill(rx + 2, ry + 2, rx + 20, ry + 26, 0xFF252B36);
                drawCrossIcon(context, rx + 11, ry + 14, 0xFFE0E6F0);
            }
        }

        // New bind button in the same bright cyan style as the reference.
        int newY = bottom - 70;
        context.fill(left + 15, newY - 1, right - 15, newY + 31, 0xFF159BCB);
        context.fill(left + 18, newY + 2, right - 18, newY + 28, 0xFF20B9E8);
        drawCenteredScaled(context, Text.literal("+  Новый бинд"),
                width / 2, newY + 10, 0xFF07131C, 0.82F);

        int closeX = right - 42;
        int closeY = top + 8;
        drawCloseButton(context, closeX, closeY,
                mouseX >= closeX && mouseX < closeX + 26 && mouseY >= closeY && mouseY < closeY + 26);

        if (contentHeight() > visibleContentBottom() - (top + CONTENT_TOP)) {
            context.drawText(textRenderer, Text.literal("Колесо мыши — прокрутка"), left + 18,
                    bottom - 51, 0xFFAAB3C4, false);
        }
        if (waitingForKey) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("Нажмите клавишу...  •  Esc — отмена"),
                    width / 2, bottom - 12, 0xFF20B9E8);
        }
    }

}
