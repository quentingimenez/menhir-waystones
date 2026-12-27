/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

public final class Pagination {
    private Pagination() {
    }

    public static int pageCount(int items, int itemsPerPage) {
        return Math.max(Math.ceilDiv(items, itemsPerPage), 1);
    }

    public static String title(String title, int page, int pageCount) {
        return pageCount > 1 ? String.format("%s (%s/%s)", title, page + 1, pageCount) : title;
    }
}
