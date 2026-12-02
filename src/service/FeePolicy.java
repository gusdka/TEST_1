package service;

// 요금 수치 모음 (여기만 바꾸면 요금 정책이 바뀐다.)
public class FeePolicy {
    public static final int FREE_MINUTES = 10;  // 회차: 10분 이내 무료
    public static final int BASE_MINUTES= 30;  // 기본 시간
    public static final int BASE_FEE= 1000;   // 기본 요금 (최소 30분)
    public static final int UNIT_MINUTES = 10;
    public static final int UNIT_FEE = 500;   // 추가 10분당 요금
    public static final int DAILY_MAX = 20000; // 하루(24시간) 최대 요금

    public static final int MINUTES_PER_DAY = 24 * 60;

    public static final int DIESEL_SURCHARGE = 10; // 디젤 할증 10%
    public static final int MEMBER_DISCOUNT = 10; // 회원 할인 10%
}
