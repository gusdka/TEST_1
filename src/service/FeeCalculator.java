package service;

import model.CompactCar;
import model.DieselEngineMountable;
import model.ElectricCar;
import model.Truck;
import model.Vehicle;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 요금 계산기: 기본 요금 -> 할증 -> 할인 -> 10원 절사
public class FeeCalculator {
    public FeeDetail calculate(Vehicle v, LocalDateTime out, boolean passValid)
    {
        long minutes = Duration.between(v.getEntryTime(),out).toMinutes();
        if (minutes < 0)
        {
            minutes = 0;
        }

        // 1. 유효한 정기권이 있으면 0원
        if(passValid)
        {
            return new FeeDetail(minutes,0,0,List.of(),0,null,true,0);
        }

        // 2. 기본 요금 (회차, 일 최대 포함)
        int base = baseFee(minutes);

        // 3. 할증: 차종별 할증 + 디젤 할증
        List<String> reasons = new ArrayList<>();
        int surchargePercent =0;
        if(v.getSurchargePercent() > 0)
        {
            surchargePercent += v.getSurchargePercent();
            reasons.add(surchargeName(v) + " " + v.getSurchargePercent() + "%");
        }
        if (v instanceof DieselEngineMountable)
        {
            surchargePercent += FeePolicy.DIESEL_SURCHARGE;
            reasons.add("디젤 " + FeePolicy.DIESEL_SURCHARGE + "%");
        }
        int surcharge = base * surchargePercent / 100;

        // 4. 할인: 차종 할인과 회원 할인 중 큰 것 하나만
        int discountPercent =0;
        String discountReason = null;
        if(v.getDiscountPercent() > 0)
        {
            discountPercent= v.getDiscountPercent();
            discountReason = discountName(v) + " " + discountPercent + "%";
        }
        boolean member = v.getDriver() != null && v.getDriver().isMember();
        if(member && FeePolicy.MEMBER_DISCOUNT > discountPercent)
        {
            discountPercent = FeePolicy.MEMBER_DISCOUNT;
            discountReason = "회원 " + discountPercent + "%";
        }

        int discount = (base + surcharge) * discountPercent / 100;

        // 5. 최종 요금 (10원 미만 절사)
        int finalFee = (base + surcharge - discount) / 10 *10;

        return new FeeDetail(minutes,base,surcharge, List.copyOf(reasons), discount, discountReason, false, finalFee);
    }

    // 주차 시간(분)으로 기본 요금 계산
    public int baseFee(long minutes)
    {
        if (minutes <= FeePolicy.FREE_MINUTES)
        {
            return 0; // 회차
        }
        long days = minutes / FeePolicy.MINUTES_PER_DAY;
        long rest = minutes % FeePolicy.MINUTES_PER_DAY;
        return (int) (days * FeePolicy.DAILY_MAX + oneDayFee(rest));
    }

    // 하루(24시간) 안의 요금, 일 최대 적용
    private  int oneDayFee(long minutes)
    {
        if (minutes == 0)
        {
            return 0;
        }
        if (minutes <= FeePolicy.BASE_MINUTES)
        {
            return FeePolicy.BASE_FEE;
        }
        long extra = minutes - FeePolicy.BASE_MINUTES;
        long units = (extra + FeePolicy.UNIT_MINUTES - 1) / FeePolicy.UNIT_MINUTES;
        // 10분 단위 올림
        long fee = FeePolicy.BASE_FEE + units* FeePolicy.UNIT_FEE;
        return (int) Math.min(fee, FeePolicy.DAILY_MAX);
    }

    private String surchargeName(Vehicle v)
    {
        return (v instanceof  Truck) ? "적재량" : "할증";

    }

    private String discountName(Vehicle v)
    {
        if (v instanceof  CompactCar)
        {
            return "경차";
        }
        if (v instanceof  ElectricCar)
        {
            return "전기차";
        }
        return "할인";
    }


}
