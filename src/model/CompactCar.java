package model;
import java.util.List;

public class CompactCar extends Car{
    public CompactCar()
    {
        super();
    }

    public CompactCar(int numberOfPeople)
    {
        super(numberOfPeople);
    }

    // 경차: 경차면 우선 -> 없으면 일반면, 50% 할인
    @Override
    public VehicleType getType()
    {
        return VehicleType.COMPACT;
    }

    @Override
    public List<SpotType> getPreferredSpotTypes()
    {
        return List.of(SpotType.COMPACT, SpotType.GENERAL);
    }

    @Override
    public int getDiscountPercent()
    {
        return 50;
    }





    public static void main(String[] args) {
        CompactCar morning = new CompactCar(2);
        morning.goForward(60);

        Vehicle v = morning;
        System.out.println("경차인가? "+ (v instanceof CompactCar));
        System.out.println("승용차인가? " + (v instanceof Car));
    }

}
