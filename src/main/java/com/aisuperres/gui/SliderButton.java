package com.aisuperres.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/** Integer slider with the vanilla look. */
public class SliderButton extends GuiButton {

    public interface Listener {
        void onChanged(int value);
    }

    public interface Formatter {
        String format(int value);
    }

    private final int min;
    private final int max;
    private final int step;
    private final Formatter formatter;
    private final Listener listener;
    private int value;
    private boolean dragging;

    public SliderButton(int id, int x, int y, int w, int h, int min, int max, int step, int value,
                        Formatter formatter, Listener listener) {
        super(id, x, y, w, h, "");
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = Math.max(min, Math.min(max, value));
        this.formatter = formatter;
        this.listener = listener;
        this.displayString = formatter.format(this.value);
    }

    private float ratio() {
        return (float) (value - min) / (float) (max - min);
    }

    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0;
    }

    @Override
    protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }
        if (dragging) {
            setFromMouse(mouseX);
        }
        mc.getTextureManager().bindTexture(buttonTextures);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        int hx = this.xPosition + (int) (ratio() * (this.width - 8));
        this.drawTexturedModalRect(hx, this.yPosition, 0, 66, 4, 20);
        this.drawTexturedModalRect(hx + 4, this.yPosition, 196, 66, 4, 20);
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (super.mousePressed(mc, mouseX, mouseY)) {
            setFromMouse(mouseX);
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        dragging = false;
    }

    private void setFromMouse(int mouseX) {
        float r = (float) (mouseX - (this.xPosition + 4)) / (float) (this.width - 8);
        r = Math.max(0.0f, Math.min(1.0f, r));
        int v = min + Math.round(r * (max - min) / step) * step;
        v = Math.max(min, Math.min(max, v));
        if (v != value) {
            value = v;
            this.displayString = formatter.format(v);
            listener.onChanged(v);
        }
    }
}
