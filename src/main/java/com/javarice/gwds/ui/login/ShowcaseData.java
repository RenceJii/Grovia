package com.javarice.gwds.ui.login;

/**
 * What the showcase panel displays, prepared by the caller from the in-memory data so the view
 * never reads services itself.
 *
 * @param dispatchCode   order code of the latest dispatch (for example ORD-50012)
 * @param dispatchPlace  where it went (customer or barangay)
 * @param dispatchStatus delivery status label, coloured by {@code Theme.statusColor}
 * @param activeSkus     products currently in stock
 * @param totalSkus      all products
 * @param weeklyUnits    units sold per day, oldest first (7 values)
 * @param dayLabels      one short label per value
 */
public record ShowcaseData(String dispatchCode, String dispatchPlace, String dispatchStatus,
                           int activeSkus, int totalSkus, int[] weeklyUnits, String[] dayLabels) {

    /** Shown when there is no data to read (the screen never looks empty). */
    public static ShowcaseData sample() {
        return new ShowcaseData("ORD-50012", "Carbon Market Stall 14", "Delivered", 1248, 1600,
                new int[]{34, 22, 48, 58, 44, 66, 82}, new String[]{"M", "T", "W", "T", "F", "S", "S"});
    }
}
