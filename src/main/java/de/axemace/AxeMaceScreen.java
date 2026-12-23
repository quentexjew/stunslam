package de.axemace;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class AxeMaceScreen extends Screen {
    private final AxeMaceClient mod;
    private final KeyBinding menuKey;
    private boolean waitingForKey = false;

    AxeMaceScreen(AxeMaceClient mod, KeyBinding menuKey) {
        super(Text.literal("AxeMace"));
        this.mod = mod;
        this.menuKey = menuKey;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 50;

        addDrawableChild(ButtonWidget.builder(enabledText(), button -> {
            mod.enabled = !mod.enabled;
            button.setMessage(enabledText());
        }).dimensions(x, y, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(keyText(), button -> {
            waitingForKey = true;
            button.setMessage(Text.literal("Taste druecken... (Esc = Abbruch)"));
        }).dimensions(x, y + 24, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(delayText(), button -> {
            mod.hitDelay = mod.hitDelay % 5 + 1;
            mod.saveConfig();
            button.setMessage(delayText());
        }).dimensions(x, y + 48, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(switchText(), button -> {
            mod.switchBack = !mod.switchBack;
            mod.saveConfig();
            button.setMessage(switchText());
        }).dimensions(x, y + 72, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), button -> close())
                .dimensions(x, y + 104, 200, 20).build());
    }

    private Text enabledText() {
        return Text.literal("Modul: " + (mod.enabled ? "AN" : "AUS"));
    }

    private Text keyText() {
        return Text.literal("Modul-Taste: ").append(mod.toggleKey.getBoundKeyLocalizedText());
    }

    private Text delayText() {
        return Text.literal("Mace-Verzoegerung: " + mod.hitDelay + " Tick(s)");
    }

    private Text switchText() {
        return Text.literal("Slot zuruecksetzen: " + (mod.switchBack ? "JA" : "NEIN"));
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingForKey) {
            if (input.key() != GLFW.GLFW_KEY_ESCAPE) {
                mod.toggleKey.setBoundKey(InputUtil.fromKeyCode(input));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            waitingForKey = false;
            clearAndInit();
            return true;
        }
        if (menuKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 70, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
