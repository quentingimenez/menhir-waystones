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

    public static boolean isNeeded(int pageCount) {
        return pageCount > 1;
    }

    public static int turn(int page, int by, int pageCount) {
        return Math.floorMod(page + by, pageCount);
    }

    public static String title(String title, int page, int pageCount) {
        return isNeeded(pageCount) ? String.format("%s (%s/%s)", title, page + 1, pageCount) : title;
    }
}
