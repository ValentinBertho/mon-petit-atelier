package com.monpetitatelier.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A file stored under /uploads is only served back when it is an image. */
class StaticResourceConfigTest {

    @Test
    void servesImages() {
        assertThat(StaticResourceConfig.isServedImage("0b7f.png")).isTrue();
        assertThat(StaticResourceConfig.isServedImage("0b7f.JPG")).isTrue();
        assertThat(StaticResourceConfig.isServedImage("0b7f.jpeg")).isTrue();
        assertThat(StaticResourceConfig.isServedImage("0b7f.webp")).isTrue();
    }

    @Test
    void neverServesAFileThatABrowserWouldOpenAsAPage() {
        assertThat(StaticResourceConfig.isServedImage("0b7f.html")).isFalse();
        assertThat(StaticResourceConfig.isServedImage("0b7f.svg")).isFalse();
        assertThat(StaticResourceConfig.isServedImage("0b7f.png.html")).isFalse();
        assertThat(StaticResourceConfig.isServedImage("0b7f")).isFalse();
    }
}
