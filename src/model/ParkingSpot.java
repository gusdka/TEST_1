package model;

// 주차면 1칸
public class ParkingSpot {
    private final String code; //자리 코드 (예: 1F-A-01)
    private final String floor; // 층 (B1, 1F, 2F)
    private final char zone;   // 구역 (A~D)
    private final int number; //번호 (1~6)
    private final SpotType type; // 면 종류
    private Vehicle vehicle; // 주차된 차 (빈칸이면 null)

    public ParkingSpot(String floor, char zone, int number, SpotType type)
    {
        this.floor = floor;
        this.zone = zone;
        this.number =number;
        this.type = type;
        this.code = String.format("%s-%c-%02d", floor,zone, number);

    }

    public boolean isEmpty()
    {
        return vehicle == null;
    }

    // 차를 세운다
    public void occupy(Vehicle v)
    {
        if (!isEmpty()) {
            throw new IllegalStateException("이미 차가 있는 칸입니다: " + code);
        }

        vehicle = v;
    }

    //차를 뺴고, 빠진 차를 돌려준다
    public Vehicle release()
    {
        Vehicle out = vehicle;
        vehicle = null;
        return out;
    }

    public String getCode() { return code;}
    public String getFloor(){ return floor;}
    public char getZone() {return zone;}
    public int getNumber() {return number;}
    public SpotType getType() {return type;}
    public Vehicle getVehicle() {return vehicle;}

}
