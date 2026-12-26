package com.example.app.gdx;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/**
 * What the graphics card does with each dot, as libGDX's own program but for its precision: a phone's card would find a place in a picture
 * with ten bits, too few for pages of 4096 dots. The dots beside a tile would show at its edges as dark lines.
 */
final class GdxShader {
    private static final String PLACES = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            void main() {
                v_color = a_color;
                v_color.a = v_color.a * (255.0 / 254.0);
                v_texCoords = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
            """;
    private static final String COLORS = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec4 v_color;
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            void main() {
                gl_FragColor = v_color * texture2D(u_texture, v_texCoords);
            }
            """;

    private GdxShader() {
    }

    static ShaderProgram make() {
        ShaderProgram made = new ShaderProgram(PLACES, COLORS);
        if (!made.isCompiled()) {
            throw new IllegalStateException("the graphics card refuses the game's program: " + made.getLog());
        }
        return made;
    }
}
