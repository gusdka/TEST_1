package service;

import model.ParkingSpot;
import model.SpotType;
import model.Vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// 주차장: 72칸을 갖고 배정 해제 검색을 담당
public class ParkingLot {
    // 빈칸을 찾는 층 순서 (입구가 있는 1층부터)
    private static final List<String> SEARCH_ORDER = List.of("1F","B1","2F");

    private final List <ParkingSpot> spots;

    public ParkingLot()
    {
        spots = new LayoutLoader().load();
    }

    // 차종의 우선 면 종류 순서대로 빈칸을 찾아 배정. 빈칸이 없으면 null
    public ParkingSpot allocate(Vehicle v)
    {
        for(SpotType type : v.getPreferredSpotTypes())
        {
            for(String floor : SEARCH_ORDER)
            {
                for (ParkingSpot s : spots)
                {
                    if (s.getFloor().equals(floor) && s.getType() == type && s.isEmpty())
                    {
                        s.occupy(v);
                        return s;
                    }
                }
            }
        }

        return null;
    }

    public boolean occupyAt(String code, Vehicle v)
    {
        for(ParkingSpot s : spots)
        {
            if(s.getCode().equals(code) && s.isEmpty())
            {
                s.occupy(v);
                return true;
            }
        }
        return false;
    }

    // 차량번호로 찾아서 칸을 비운다. 없으며 null
    public ParkingSpot release(String plate)
    {
        Optional<ParkingSpot> found = findByPlate(plate);
        if (found.isEmpty())
        {
            return null;
        }
        found.get().release();
        return found.get();
    }

    // 차량번호로 주차도니 칸 찾기
    public Optional<ParkingSpot> findByPlate(String plate)
    {
        for(ParkingSpot s : spots)
        {
            if (!s.isEmpty() && s.getVehicle().getPlate().equals(plate))
            {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    public List<String> getFloors()
    {
        return LayoutLoader.FLOORS;
    }

    // 한 층의 칸 목록 (구역 A->D, 번호 01->06 순서)
    public List<ParkingSpot> getSpotsOn(String floor)
    {
        List<ParkingSpot> result = new ArrayList<>();
        for(ParkingSpot s : spots)
        {
            if (s.getFloor().equals(floor))
            {
                result.add(s);
            }
        }
        return result;
    }

    // 종류별 빈칸 수
    public int countEmpty(SpotType t)
    {
        int count =0;
        for(ParkingSpot s : spots)
        {
            if(s.getType() == t && s.isEmpty())
            {
                count++;
            }
        }

        return count;
    }

}
