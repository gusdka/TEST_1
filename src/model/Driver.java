package model;

public class Driver
{
    private String driverName;
    private String phone; // 연락처
    private boolean member; // 회원 여부 (회원이면 10% 할인)
    private Vehicle vehicle;

    public Driver(String driverName)
    {
        this.driverName = driverName;
    }

    public Driver(String driverName,String phone, boolean member)
    {
        this.driverName = driverName;
        this.phone = phone;
        this.member = member;
    }

    public void purchase(Vehicle v)
    {
        vehicle = v;
    }

    public void driveAtSpeed(int speed)
    {
        vehicle.goForward(speed);
    }

    public String getName()
    {
        return driverName;
    }

    public Vehicle getVehicle()
    {
        return vehicle;
    }

    public String getPhone()
    {
        return phone;
    }

    public boolean isMember()
    {
        return member;
    }



    public static void main(String[] args)
    {
        Driver carDriver = new Driver("john");
        Driver truckDriver = new Driver("jane");

        Vehicle c = new Car(4);
        carDriver.purchase(c);
        truckDriver.purchase(new Truck(1000));

        System.out.println(carDriver.getName());
        carDriver.driveAtSpeed(100);
        System.out.println();

        System.out.println(truckDriver.getName());
        truckDriver.driveAtSpeed(80);
        System.out.println();
    }
}