package model;
import java.util.List;

public class ElectricCar extends Car {
    public ElectricCar() {
        super();
    }

    public ElectricCar(int people) {
        super(people);
    }

    // 전기차: 충전면 우선 -> 없으면 일반면, 30% 할인
    @Override
    public VehicleType getType() {
        return VehicleType.ELECTRIC;
    }

    @Override
    public List<SpotType> getPreferredSpotTypes() {
        return List.of(SpotType.EV, SpotType.GENERAL);
    }

    @Override
    public int getDiscountPercent() {
        return 30;
    }

}
