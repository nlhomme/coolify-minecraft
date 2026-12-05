package io.github.nlhomme.coolifymc.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogFormatterTest {
    @Test
    void cleanRemovesAnsiAndControlCharacters() {
        assertEquals("red text  x", LogFormatter.clean("\u001B[31mred\u001B[0m text\tx\u0007"));
    }

    @Test
    void linesDropsBlankLines() {
        assertEquals(List.of("a", "b"), LogFormatter.lines("a\r\n\n  \nb\n"));
    }

    @Test
    void tailKeepsTheEnd() {
        assertEquals(List.of("c", "d"), LogFormatter.tail(List.of("a", "b", "c", "d"), 2));
        assertEquals(List.of("a"), LogFormatter.tail(List.of("a"), 5));
    }

    @Test
    void bookPagesWrapAndKeepTheLastPages() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            lines.add("line " + i);
        }
        List<String> pages = LogFormatter.bookPages(lines, 19, 10, 3);
        assertEquals(3, pages.size());
        assertTrue(pages.get(2).endsWith("line 99"));

        List<String> wrapped = LogFormatter.bookPages(List.of("aaaa bbbb cccc dddd eeee"), 10, 14, 5);
        assertEquals(List.of("aaaa bbbb\ncccc dddd\neeee"), wrapped);
        assertEquals(List.of("(empty log)"), LogFormatter.bookPages(List.of(), 19, 14, 5));
    }

    @Test
    void truncateAddsEllipsis() {
        assertEquals("abc…", LogFormatter.truncate("abcdef", 4));
        assertEquals("ab", LogFormatter.truncate("ab", 4));
    }
}
