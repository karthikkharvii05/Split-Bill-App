package com.smartbillapp.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class MoneyUtils {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_EVEN;

    public static BigDecimal format(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE) 
                             : amount.setScale(SCALE, ROUNDING_MODE);
    }

    public static String formatRupees(BigDecimal amount) {
        BigDecimal val = amount == null ? BigDecimal.ZERO : amount.setScale(SCALE, RoundingMode.HALF_UP);
        java.text.NumberFormat rupeeFormat = java.text.NumberFormat.getCurrencyInstance(new java.util.Locale("en", "IN"));
        return rupeeFormat.format(val);
    }

    /**
     * Splits an amount equally among N participants, allocating penny remainders 
     * cleanly so the sum of splits strictly matches totalAmount.
     */
    public static List<BigDecimal> splitEqually(BigDecimal totalAmount, int numParticipants) {
        if (numParticipants <= 0) {
            throw new IllegalArgumentException("Number of participants must be greater than zero");
        }

        BigDecimal formattedTotal = format(totalAmount);
        BigDecimal baseShare = formattedTotal.divide(BigDecimal.valueOf(numParticipants), SCALE, RoundingMode.DOWN);
        BigDecimal totalAllocated = baseShare.multiply(BigDecimal.valueOf(numParticipants));
        BigDecimal remainder = formattedTotal.subtract(totalAllocated);

        List<BigDecimal> shares = new ArrayList<>(numParticipants);
        BigDecimal oneCent = new BigDecimal("0.01");

        for (int i = 0; i < numParticipants; i++) {
            if (remainder.compareTo(BigDecimal.ZERO) > 0) {
                shares.add(baseShare.add(oneCent));
                remainder = remainder.subtract(oneCent);
            } else {
                shares.add(baseShare);
            }
        }

        return shares;
    }
}