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
}
