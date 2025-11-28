package com.ppzpulse.util;

public class NumberToWordsIndian {
    private static final String[] ones = {"", "One","Two","Three","Four","Five","Six","Seven","Eight","Nine","Ten",
        "Eleven","Twelve","Thirteen","Fourteen","Fifteen","Sixteen","Seventeen","Eighteen","Nineteen"};
    private static final String[] tens = {"", "", "Twenty","Thirty","Forty","Fifty","Sixty","Seventy","Eighty","Ninety"};

    public static String toWords(double amount) {
        long rupees = (long)Math.floor(amount + 1e-9);
        int paise = (int)Math.round((amount - rupees) * 100.0);
        StringBuilder sb = new StringBuilder();
        if (rupees == 0) sb.append("Zero");
        else sb.append(intToIndianWords(rupees));
        sb.append(" Rupees");
        if (paise > 0) sb.append(" and ").append(intToIndianWords(paise)).append(" Paise");
        sb.append(" Only");
        return sb.toString();
    }

    private static String intToIndianWords(long n) {
        if (n == 0) return "Zero";
        StringBuilder sb = new StringBuilder();
        sb.append(section(n / 10000000, "Crore"));
        sb.append(section((n / 100000) % 100, "Lakh"));
        sb.append(section((n / 1000) % 100, "Thousand"));
        long hundreds = (n / 100) % 10;
        if (hundreds > 0) sb.append(ones[(int)hundreds]).append(" Hundred ");
        int lastTwo = (int)(n % 100);
        if (lastTwo > 0) sb.append(twoDigits(lastTwo)).append(" ");
        return sb.toString().trim().replaceAll(" +", " ");
    }

    private static String section(long val, String label) {
        if (val == 0) return "";
        return twoDigits((int)val) + " " + label + " ";
    }

    private static String twoDigits(int n) {
        if (n < 20) return ones[n];
        int t = n / 10, o = n % 10;
        return tens[t] + (o == 0 ? "" : " " + ones[o]);
    }
}
