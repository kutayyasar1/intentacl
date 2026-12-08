package com.intentacl.validation;

/**
 * Doğrulayıcının ayarlanabilir sınırları.
 *
 * @param maxRules         bir yanıttaki en fazla kural sayısı (şemadaki maxItems ile aynı)
 * @param maxPortRangeSize bir port aralığındaki en fazla port sayısı. Ryu rest_firewall yalnızca tek
 *                         port kabul ettiğinden aralıklar bağdaştırıcıda port başına bir kurala bölünür.
 */
public record ValidationOptions(int maxRules, int maxPortRangeSize) {

    public static final ValidationOptions DEFAULTS = new ValidationOptions(20, 256);

    public ValidationOptions {
        if (maxRules < 1 || maxPortRangeSize < 1) {
            throw new IllegalArgumentException("Sınırlar pozitif olmalı");
        }
    }
}
