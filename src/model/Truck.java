package model;
import java.util.List;

public class Truck extends Car implements DieselEngineMountable
{
    private int load;

    public Truck()
    {
        load = 0;
    }

    public Truck(int l)
    {
        load = l;
    }

    @Override
    public VehicleType getType()
    {
        return VehicleType.TRUCK;
    }

    @Override
    public List<SpotType> getPreferredSpotTypes()
    {
        return List.of(SpotType.LARGE);
    }

    // 적재량 1,000kg 이하 20%, 5000kg 이하 50%, 그 초과 100%
    @Override
    public int getSurchargePercent()
    {
        if (load <= 1000)
        {
            return 20;
        }
        if (load <= 5000)
        {
            return 50;

        }
        return 100;
    }




    public void takeLoad(int cargoWeight)
    {
        load = cargoWeight;
    }

    public void goForward(int speed)
    {
        super.goForward(speed);
        System.out.println("With cargo load: " + getLoad() + "kg");
    }

    @Override
    public void putDieselEngine(int capacity)
    {
        System.out.println("The truck is now equipped with "
                + capacity + "cc diesel engine.");
    }

    public int getLoad()
    {
        return load;
    }
    
    public void setLoad(int updateLoad)
    {
        load = updateLoad;
    }

    public static void main(String[] args)
    {
        Truck t = new Truck();
        t.putPeople(2);
        t.takeLoad(2000);
        t.goForward(80);
    }
}
