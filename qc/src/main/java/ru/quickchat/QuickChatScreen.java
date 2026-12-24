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
    private static final int CONTENT_TOP = 92;
    private static final int CARD_HEADER = 40;
    private static final int MESSAGE_HEIGHT = 36;
    private static final int ADD_HEIGHT = 34;
    private static final int FOOTER_HEIGHT = 48;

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

    private int panelWidth() { return Math.min(560, width - 28); }
    private int panelLeft() { return (width - panelWidth()) / 2; }
    private int panelTop() { return 12; }
    private int panelBottom() { return height - 12; }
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
                    Text.literal("＋  Добавить сообщение"), button -> {
                        saveFields();
                        QuickChatClient.BINDS.get(bindIndex).messages.add("");
                        QuickChatClient.saveConfig();
                        client.setScreen(new QuickChatScreen());
                    }).dimensions(fieldX(), CONTENT_TOP + CARD_HEADER, fieldWidth() + 28, 28).build());

            widgets.height = CARD_HEADER + bind.messages.size() * MESSAGE_HEIGHT + ADD_HEIGHT;
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("＋  Новый бинд"), button -> {
            saveFields();
            QuickChatClient.BINDS.add(new QuickChatClient.QuickBind());
            QuickChatClient.saveConfig();
            client.setScreen(new QuickChatScreen());
        }).dimensions(left + 16, height - FOOTER_HEIGHT - 40, panelWidth() - 32, 34).build());

        addDrawableChild(ButtonWidget.builder(Text.empty(), button -> close())
                .dimensions(right - 42, HEADER_TOP + 2, 26, 26).build());

        positionAll();
    }

    private int contentHeight() {
        int total = 0;
        for (BindWidgets widgets : bindWidgets) total += widgets.height + 12;
        return total;
    }

    private int visibleContentBottom() { return height - FOOTER_HEIGHT - 52; }

    private void positionAll() {
        int y = CONTENT_TOP - scrollOffset;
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


    private void drawCloseButton(DrawContext context, int x, int y, boolean hovered) {
        int border = hovered ? 0xFFB96B58 : 0xFF75664C;
        int face = hovered ? 0xFF392329 : 0xFF20232B;
        int cross = hovered ? 0xFFFFB5A4 : 0xFFE5D6B8;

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
        // Inventory-style backdrop: darkened world with a compact, gold-framed window.
        renderBackground(context, mouseX, mouseY, delta);
        int left = panelLeft();
        int right = left + panelWidth();
        int top = panelTop();
        int bottom = panelBottom();

        // Outer gold frame and inset dark panel.
        context.fill(left - 3, top - 3, right + 3, bottom + 3, 0xFF090B10);
        context.fill(left - 2, top - 2, right + 2, bottom + 2, 0xFFE5B85F);
        context.fill(left, top, right, bottom, 0xFF171820);
        context.fill(left + 3, top + 3, right - 3, bottom - 3, 0xFF24232A);
        context.fill(left + 8, top + 8, right - 8, top + 48, 0xFF17191F);
        context.fill(left + 8, top + 49, right - 8, top + 50, 0xFF6D5735);

        // Inventory-style title.
        context.drawText(textRenderer, Text.literal("QUICKCHAT"), left + 20, top + 15, 0xFF70E879, true);
        context.drawText(textRenderer, Text.literal("Быстрые сообщения и команды"), left + 20, top + 30,
                0xFFD0C8B8, false);

        // Each bind is a dark inventory card with a gold edge and recessed message slots.
        for (int i = 0; i < bindWidgets.size(); i++) {
            BindWidgets widgets = bindWidgets.get(i);
            int y = widgets.y;
            int cardBottom = y + widgets.height - 2;
            if (cardBottom < CONTENT_TOP || y > visibleContentBottom()) continue;

            int x1 = cardLeft();
            int x2 = cardRight();
            context.fill(x1 - 1, y - 1, x2 + 1, cardBottom + 1, 0xFF090A0E);
            context.fill(x1, y, x2, cardBottom, 0xFFB58B4B);
            context.fill(x1 + 2, y + 2, x2 - 2, cardBottom - 2, 0xFF292831);
            context.fill(x1 + 5, y + 5, x2 - 5, y + CARD_HEADER - 5, 0xFF1B1C24);
            context.drawText(textRenderer, Text.literal("БИНД " + (i + 1)), x1 + 18, y + 12,
                    0xFFF1D69B, true);

            // Recessed inventory slots behind every editable message.
            for (int j = 0; j < widgets.fields.size(); j++) {
                int rowY = y + CARD_HEADER + j * MESSAGE_HEIGHT;
                int slotLeft = fieldX() - 3;
                int slotRight = x2 - 8;
                context.fill(slotLeft, rowY - 2, slotRight, rowY + 30, 0xFF111219);
                context.fill(slotLeft + 1, rowY - 1, slotRight - 1, rowY + 29, 0xFF393640);
                context.fill(slotLeft + 2, rowY, slotRight - 2, rowY + 28, 0xFF20212A);
            }

            int addY = y + CARD_HEADER + widgets.fields.size() * MESSAGE_HEIGHT;
            context.fill(fieldX() - 3, addY - 2, x2 - 8, addY + 30, 0xFF111219);
            context.fill(fieldX() - 2, addY - 1, x2 - 9, addY + 29, 0xFF6F5938);
            context.fill(fieldX() - 1, addY, x2 - 10, addY + 28, 0xFF252630);
        }

        // Footer styled like the bottom row of an inventory window.
        context.fill(left + 10, bottom - 45, right - 10, bottom - 44, 0xFF6D5735);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Клавиши биндов настраиваются нажатием на кнопку справа"),
                width / 2, bottom - 32, 0xFFC9BEAA);

        super.render(context, mouseX, mouseY, delta);

        // Custom pixel-art close control, drawn over the invisible clickable widget.
        drawCloseButton(context, right - 42, top + 8,
                mouseX >= right - 42 && mouseX < right - 16
                        && mouseY >= top + 8 && mouseY < top + 34);

        if (contentHeight() > visibleContentBottom() - CONTENT_TOP) {
            context.drawText(textRenderer, Text.literal("Колесо мыши — прокрутка"), left + 18,
                    height - FOOTER_HEIGHT - 2, 0xFFD0C8B8, false);
        }
        if (waitingForKey) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("Нажмите клавишу для бинда  •  Esc — отмена"),
                    width / 2, height - 12, 0xFFFFD166);
        }
    }
}
