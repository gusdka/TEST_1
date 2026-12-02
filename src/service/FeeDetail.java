package service;

import java.util.List;

// FeeCalculator가 계산한 요금 내역 (서비스 내부용)
public record FeeDetail (
    long minutes,
    int baseFee,
    int surchargeAmount, List<String> surchargeReasons,
    int discountAmount, String discountReason,
    boolean passApplied,
    int finalFee) {
}