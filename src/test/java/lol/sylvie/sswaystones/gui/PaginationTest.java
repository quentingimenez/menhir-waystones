/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PaginationTest {
    @Test
    void countsPages() {
        assertEquals(1, Pagination.pageCount(0, 45));
        assertEquals(1, Pagination.pageCount(45, 45));
        assertEquals(2, Pagination.pageCount(46, 45));
        assertEquals(3, Pagination.pageCount(91, 45));
    }

    @Test
    void titleOnlyCountsSeveralPages() {
        assertEquals("Home", Pagination.title("Home", 0, 1));
        assertEquals("Home (2/3)", Pagination.title("Home", 1, 3));
    }
}
