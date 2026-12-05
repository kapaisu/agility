package dev.agility.bridge;

import dev.agility.api.ui.Canvas;
import dev.agility.api.ui.Font;
import dev.agility.api.ui.Picture;

abstract class Painter implements Canvas {
    static final Atlas ATLAS = new Atlas();
    static final Masks MASKS = new Masks(ATLAS);
    private static final int DEPTH = 64;
    private final float[] saved = new float[DEPTH * 3];
    private final int[] clips = new int[DEPTH + 1];
    private int depth;
    float offsetX, offsetY;
    private float alpha = 1;
    private float scale = 1;

    abstract float guiScale();
    abstract void openQuads();
    abstract void quad(Object texture, int x, int y, int width, int height, int u, int v, int uWidth, int vHeight, int textureWidth, int textureHeight, int argb);
    abstract void closeQuads();
    abstract Object atlasTexture();
    abstract void scissor(int x0, int y0, int x1, int y1);
    abstract void unscissor();
    abstract void vanillaText(String text, float x, float y, int argb);

    void beginFrame() {
        depth = 0;
        clips[0] = 0;
        offsetX = offsetY = 0;
        alpha = 1;
        scale = Math.max(1, guiScale());
        ATLAS.resetIfFull();
    }

    void endFrame() {
        while (depth > 0) { pop(); }
        for (; clips[0] > 0; clips[0]--) { unscissor(); }
    }

    @Override public float scale() { return scale; }

    @Override public void push() {
        if (depth == DEPTH) { throw new IllegalStateException("Canvas push depth is limited to " + DEPTH); }
        saved[depth * 3] = offsetX;
        saved[depth * 3 + 1] = offsetY;
        saved[depth * 3 + 2] = alpha;
        clips[++depth] = 0;
    }

    @Override public void pop() {
        if (depth == 0) { throw new IllegalStateException("Canvas pop without push"); }
        for (; clips[depth] > 0; clips[depth]--) { unscissor(); }
        depth--;
        offsetX = saved[depth * 3];
        offsetY = saved[depth * 3 + 1];
        alpha = saved[depth * 3 + 2];
    }

    @Override public void translate(float x, float y) { offsetX += x; offsetY += y; }
    @Override public void opacity(float value) { alpha *= Math.max(0, Math.min(1, value)); }

    @Override public void clip(float x, float y, float width, float height) {
        float left = x + offsetX, top = y + offsetY;
        scissor((int) Math.floor(left), (int) Math.floor(top), (int) Math.ceil(left + Math.max(0, width)), (int) Math.ceil(top + Math.max(0, height)));
        clips[depth]++;
    }

    int color(int argb) {
        if (alpha >= 1) { return argb; }
        return Math.round((argb >>> 24) * alpha) << 24 | argb & 0xffffff;
    }

    private int px(float value) { return Math.round(value * scale); }

    @Override public void fill(int x, int y, int width, int height, int argb) { rect(x, y, width, height, 0, argb); }

    @Override public void roundedRect(int x, int y, int width, int height, int radius, int argb) { rect(x, y, width, height, radius, argb); }

    @Override public void rect(float x, float y, float width, float height, float radius, int argb) {
        rect(x, y, width, height, radius, radius, radius, radius, argb);
    }

    @Override public void rect(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int argb) {
        int color = color(argb);
        if (color >>> 24 == 0 || !(width > 0) || !(height > 0)) { return; }
        int x0 = px(x + offsetX), y0 = px(y + offsetY), w = px(x + offsetX + width) - x0, h = px(y + offsetY + height) - y0;
        if (w <= 0 || h <= 0) { return; }
        int limit = Math.min(Math.min(w, h) / 2, Masks.MAX);
        openQuads();
        rounded(x0, y0, w, h, radius(topLeft, limit), radius(topRight, limit), radius(bottomRight, limit), radius(bottomLeft, limit), color);
        closeQuads();
    }

    @Override public void circle(float centerX, float centerY, float radius, int argb) {
        rect(centerX - radius, centerY - radius, radius * 2, radius * 2, radius, argb);
    }

    @Override public void outline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        int color = color(argb);
        if (color >>> 24 == 0 || !(width > 0) || !(height > 0) || !(thickness > 0)) { return; }
        int x0 = px(x + offsetX), y0 = px(y + offsetY), w = px(x + offsetX + width) - x0, h = px(y + offsetY + height) - y0;
        if (w <= 0 || h <= 0) { return; }
        int r = radius(radius, Math.min(Math.min(w, h) / 2, Masks.MAX));
        int t = Math.max(1, Math.min(px(thickness), Math.min(w, h) / 2));
        openQuads();
        if (r == 0) {
            solid(x0, y0, w, t, color);
            solid(x0, y0 + h - t, w, t, color);
            solid(x0, y0 + t, t, h - t * 2, color);
            solid(x0 + w - t, y0 + t, t, h - t * 2, color);
        } else {
            int mask = t >= r ? MASKS.corner(r) : MASKS.ring(r, t), edge = Math.max(r, t);
            corners(mask, x0, y0, w, h, r, color);
            solid(x0 + r, y0, w - r * 2, t, color);
            solid(x0 + r, y0 + h - t, w - r * 2, t, color);
            solid(x0, y0 + edge, t, h - edge * 2, color);
            solid(x0 + w - t, y0 + edge, t, h - edge * 2, color);
            if (t > r) {
                solid(x0, y0 + r, r, t - r, color);
                solid(x0, y0 + h - t, r, t - r, color);
                solid(x0 + w - r, y0 + r, r, t - r, color);
                solid(x0 + w - r, y0 + h - t, r, t - r, color);
            }
        }
        closeQuads();
    }

    @Override public void shadow(float x, float y, float width, float height, float radius, float blur, int argb) {
        int color = color(argb);
        if (color >>> 24 == 0 || !(width > 0) || !(height > 0)) { return; }
        int x0 = px(x + offsetX), y0 = px(y + offsetY), w = px(x + offsetX + width) - x0, h = px(y + offsetY + height) - y0;
        if (w <= 0 || h <= 0) { return; }
        int b = Math.max(1, Math.min(px(blur), Math.min(Math.min(w, h) / 2, Masks.MAX / 3)));
        int r = Math.max(0, Math.min(px(radius), Math.min(Math.min(w, h) / 2 - b, Masks.MAX - b * 2)));
        int tile = r + b * 2, mask = MASKS.shadow(r, b);
        if (mask < 0) { return; }
        int left = x0 - b, top = y0 - b, outerW = w + b * 2, outerH = h + b * 2, u = mask >>> 16, v = mask & 0xffff;
        Object atlas = atlasTexture();
        openQuads();
        corners(mask, left, top, outerW, outerH, tile, color);
        int middleW = outerW - tile * 2, middleH = outerH - tile * 2;
        if (middleW > 0) {
            quad(atlas, left + tile, top, middleW, tile, u + tile - 1, v, 1, tile, Atlas.SIZE, Atlas.SIZE, color);
            quad(atlas, left + tile, top + outerH - tile, middleW, tile, u + tile - 1, v + tile, 1, -tile, Atlas.SIZE, Atlas.SIZE, color);
        }
        if (middleH > 0) {
            quad(atlas, left, top + tile, tile, middleH, u, v + tile - 1, tile, 1, Atlas.SIZE, Atlas.SIZE, color);
            quad(atlas, left + outerW - tile, top + tile, tile, middleH, u + tile, v + tile - 1, -tile, 1, Atlas.SIZE, Atlas.SIZE, color);
        }
        solid(left + tile, top + tile, middleW, middleH, color);
        closeQuads();
    }

    @Override public void text(Font font, String text, float x, float y, int argb) {
        if (!(font instanceof GameFont game)) { Canvas.super.text(font, text, x, y, argb); return; }
        int color = color(argb);
        if (color >>> 24 == 0 || text.isEmpty()) { return; }
        Face face = game.face;
        Glyphs glyphs = face.glyphs(game.size() * scale);
        float units = glyphs.scale, pen = (x + offsetX) * scale;
        int baseline = px(y + offsetY + game.ascent());
        Object atlas = atlasTexture();
        openQuads();
        int previous = 0;
        for (int i = 0; i < text.length();) {
            int codepoint = text.codePointAt(i);
            i += Character.charCount(codepoint);
            pen += face.kerning(previous, codepoint) * units;
            previous = codepoint;
            int whole = (int) Math.floor(pen);
            int phase = Math.min(Glyphs.PHASES - 1, (int) ((pen - whole) * Glyphs.PHASES));
            int id = glyphs.find(ATLAS, codepoint, phase);
            if (id >= 0 && glyphs.width(id) > 0) {
                int at = glyphs.position(id);
                quad(atlas, whole + glyphs.left(id), baseline + glyphs.top(id), glyphs.width(id), glyphs.height(id),
                        at >>> 16, at & 0xffff, glyphs.width(id), glyphs.height(id), Atlas.SIZE, Atlas.SIZE, color);
            }
            pen += face.advance(codepoint) * units;
        }
        closeQuads();
    }

    @Override public void text(String text, int x, int y, int argb) {
        int color = color(argb);
        if (color >>> 24 >= 4) { vanillaText(text, x + offsetX, y + offsetY, color); }
    }

    @Override public void picture(Picture picture, float x, float y, float width, float height) {
        draw(picture, x, y, width, height, 0, 0, picture.width(), picture.height());
    }

    @Override public void picture(Picture picture, int x, int y, int width, int height, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
        draw(picture, x, y, width, height, sourceX, sourceY, sourceWidth, sourceHeight);
    }

    private void draw(Picture picture, float x, float y, float width, float height, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
        int color = color(0xffffffff);
        if (!(picture instanceof GamePicture texture) || !texture.open() || color >>> 24 == 0) { return; }
        int x0 = px(x + offsetX), y0 = px(y + offsetY), w = px(x + offsetX + width) - x0, h = px(y + offsetY + height) - y0;
        if (w <= 0 || h <= 0) { return; }
        openQuads();
        quad(texture.id, x0, y0, w, h, sourceX, sourceY, sourceWidth, sourceHeight, texture.width(), texture.height(), color);
        closeQuads();
    }

    private int radius(float value, int limit) { return Math.max(0, Math.min(limit, px(value))); }

    private void solid(int x, int y, int width, int height, int color) {
        if (width > 0 && height > 0) { quad(atlasTexture(), x, y, width, height, Atlas.WHITE, Atlas.WHITE, 1, 1, Atlas.SIZE, Atlas.SIZE, color); }
    }

    private void rounded(int x, int y, int w, int h, int tl, int tr, int br, int bl, int color) {
        if ((tl | tr | br | bl) == 0) { solid(x, y, w, h, color); return; }
        int left = Math.max(tl, bl), right = Math.max(tr, br);
        solid(x + left, y, w - left - right, h, color);
        int inner = Math.min(tl, bl);
        solid(x, y + tl, inner, h - tl - bl, color);
        if (tl < bl) { solid(x + inner, y, left - inner, h - bl, color); }
        else { solid(x + inner, y + tl, left - inner, h - tl, color); }
        inner = Math.min(tr, br);
        solid(x + w - inner, y + tr, inner, h - tr - br, color);
        if (tr < br) { solid(x + w - right, y, right - inner, h - br, color); }
        else { solid(x + w - right, y + tr, right - inner, h - tr, color); }
        if (tl == tr && tr == br && br == bl) { corners(MASKS.corner(tl), x, y, w, h, tl, color); return; }
        corner(tl, x, y, false, false, color);
        corner(tr, x + w - tr, y, true, false, color);
        corner(br, x + w - br, y + h - br, true, true, color);
        corner(bl, x, y + h - bl, false, true, color);
    }

    private void corner(int r, int x, int y, boolean flipX, boolean flipY, int color) {
        if (r == 0) { return; }
        int mask = MASKS.corner(r);
        if (mask < 0) { solid(x, y, r, r, color); return; }
        int u = mask >>> 16, v = mask & 0xffff;
        quad(atlasTexture(), x, y, r, r, flipX ? u + r : u, flipY ? v + r : v, flipX ? -r : r, flipY ? -r : r, Atlas.SIZE, Atlas.SIZE, color);
    }

    private void corners(int mask, int x, int y, int w, int h, int r, int color) {
        if (mask < 0) {
            solid(x, y, r, r, color);
            solid(x + w - r, y, r, r, color);
            solid(x + w - r, y + h - r, r, r, color);
            solid(x, y + h - r, r, r, color);
            return;
        }
        int u = mask >>> 16, v = mask & 0xffff;
        Object atlas = atlasTexture();
        quad(atlas, x, y, r, r, u, v, r, r, Atlas.SIZE, Atlas.SIZE, color);
        quad(atlas, x + w - r, y, r, r, u + r, v, -r, r, Atlas.SIZE, Atlas.SIZE, color);
        quad(atlas, x + w - r, y + h - r, r, r, u + r, v + r, -r, -r, Atlas.SIZE, Atlas.SIZE, color);
        quad(atlas, x, y + h - r, r, r, u, v + r, r, -r, Atlas.SIZE, Atlas.SIZE, color);
    }
}
