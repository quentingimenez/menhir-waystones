/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

final class Pagination {
    private Pagination() {
    }

    static int pageCount(int items, int itemsPerPage) {
        return Math.max(Math.ceilDiv(items, itemsPerPage), 1);
    }

    static String title(String title, int page, int pageCount) {
        return pageCount > 1 ? String.format("%s (%s/%s)", title, page + 1, pageCount) : title;
    }
}
