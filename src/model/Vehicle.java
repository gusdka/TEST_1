package model;

import java.time.LocalDateTime;
import java.util.List;

//모든 차량의 부모 (추상 클래스)
//차종마다 다른 규칙(주차면, 할증, 할인)은 자식 클래스가 오버라이딩해서 정한다

public abstract class Vehicle
{
    private int weight;
    private String plate; // 차량번호
    private LocalDateTime entryTime;  // 입차 시각
    private Driver driver;   // 운전


    public Vehicle()
    {
        weight = 0;
    }

    public Vehicle(int w)
    {
        weight = w;
    }

    public void goForward(int speed)
    {
        System.out.println("Going forward at the speed of " + speed + "km/h");
    }


    // ==== 차종마다 오버라이딩하는 메서드 (다형성) ====

    public abstract VehicleType getType();     // 차종
    public abstract List<SpotType> getPreferredSpotTypes();  //배정 받을 주차면( 앞이 우선)

    public int getSurchargePercent() { return 0; } // 할증률(%) 기본 0
    public int getDiscountPercent() { return 0;}  // 할인률(%) 기본 0

    // ==== getter/ setter ==

    public int getWeight()
    {
        return weight;
    }
    public void setWeight(int updateWeight)
    {
        weight = updateWeight;
    }

    public String getPlate() { return plate; }
    public void setPlate(String plate) {this.plate = plate;}

    public LocalDateTime getEntryTime() { return entryTime;}
    public void setEntryTime(LocalDateTime entryTime) { this.entryTime = entryTime;}

    public Driver getDriver() {return driver;}
    public void setDriver(Driver driver) { this.driver = driver;}
}
