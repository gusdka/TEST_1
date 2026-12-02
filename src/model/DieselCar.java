package model;

// 디젤 승용차: 일반 승용차와 같지만 디젤 엔진을 달아 디젤 할증(10%) 대상
public class DieselCar extends Car implements DieselEngineMountable{
    public DieselCar()
    {
        super();
    }

    public DieselCar(int numberOfPeole)
    {
        super(numberOfPeole);
    }

    @Override
    public void putDieselEngine(int capacity)
    {
        System.out.println("The car is equipped with " + capacity + "cc disel engine.");
    }

}
