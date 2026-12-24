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

        addDrawableChild(ButtonWidget.builder(Text.literal("×"), button -> close())
                .dimensions(right - 34, HEADER_TOP + 2, 22, 22).build());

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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int left = panelLeft();
        int right = left + panelWidth();
        int top = panelTop();
        int bottom = panelBottom();

        // Main dark panel, subtle border and cyan header accent.
        context.fill(left - 1, top - 1, right + 1, bottom + 1, 0xFF080D16);
        context.fill(left, top, right, bottom, 0xF0181D27);
        context.fill(left, top, right, top + 3, 0xFF22BCEB);
        context.fill(left + 1, top + 54, right - 1, top + 56, 0xFF303744);

        // Header logo and title.
        context.fill(left + 18, top + 14, left + 52, top + 45, 0xFF20B9E8);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("•••"), left + 35, top + 23, 0xFF06202C);
        context.drawText(textRenderer, Text.literal("Quick"), left + 66, top + 13, 0xFFFFFFFF, true);
        context.drawText(textRenderer, Text.literal("Chat"), left + 111, top + 13, 0xFF20BCEB, true);
        context.drawText(textRenderer, Text.literal("Настройка быстрых сообщений"), left + 66, top + 34, 0xFFB5BECE, false);

        for (int i = 0; i < bindWidgets.size(); i++) {
            BindWidgets widgets = bindWidgets.get(i);
            int y = widgets.y;
            int cardBottom = y + widgets.height - 2;
            if (cardBottom < CONTENT_TOP || y > visibleContentBottom()) continue;
            int cardLeft = cardLeft();
            int cardRight = cardRight();
            context.fill(cardLeft, y, cardRight, cardBottom, 0xFF242A35);
            context.fill(cardLeft, y + 8, cardLeft + 5, cardBottom - 8, 0xFF20B9E8);
            context.fill(cardLeft + 5, y, cardRight, y + 2, 0xFF343C49);
            context.drawText(textRenderer, Text.literal("Бинд " + (i + 1)), cardLeft + 22, y + 12, 0xFFFFFFFF, true);

            int addY = y + CARD_HEADER + widgets.fields.size() * MESSAGE_HEIGHT;
            context.fill(fieldX(), addY, cardRight - 10, addY + 28, 0xFF202631);
            context.fill(fieldX(), addY, cardRight - 10, addY + 1, 0xFF46505F);
        }

        // Footer hint always reflects the currently assigned Minecraft key.
        context.fill(left + 16, height - 58, right - 16, height - 57, 0xFF303744);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("ⓘ  Нажмите " + QuickChatClient.getOpenMenuKeyName() + ", чтобы открыть меню"),
                width / 2, height - 43, 0xFF9AA6B9);

        super.render(context, mouseX, mouseY, delta);

        if (contentHeight() > visibleContentBottom() - CONTENT_TOP) {
            context.drawText(textRenderer, Text.literal("Колесо мыши — прокрутка"), left + 18,
                    height - FOOTER_HEIGHT - 2, 0xFF9AA6B9, false);
        }
        if (waitingForKey) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("Нажмите клавишу для бинда  •  Esc — отмена"),
                    width / 2, height - 12, 0xFFFFD166);
        }
    }
}
