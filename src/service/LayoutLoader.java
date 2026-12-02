package service;

import model.ParkingSpot;
import model.SpotType;

import java.util.ArrayList;
import java.util.List;

// 주차장 72칸 만들기, (3개 층 x 4개 구역 x 6칸)

public class LayoutLoader {
    public static final List<String> FLOORS = List.of("B1", "1F", "2F");
    public static final char[] ZONES = {'A','B','C','D'};
    public static final int SPORTS_PER_ZONE = 6;

    public List<ParkingSpot> load()
    {
        List<ParkingSpot> spots = new ArrayList<>();
        for(String floor : FLOORS)
        {
            for(char zone :ZONES)
            {
                for(int n = 1; n <= SPORTS_PER_ZONE; n++)
                {
                    spots.add(new ParkingSpot(floor,zone,n,typeOf(floor, zone)));
                }
            }
        }
        return spots;
    }

    //층 구역에 따라 면 종류 정하기
    private  SpotType typeOf(String floor, char zone)
    {
        if (floor.equals("1F") && zone =='C') return SpotType.EV;
        if (floor.equals("1F") && zone == 'D') return SpotType.COMPACT;
        if(floor.equals("B1") && zone == 'D') return SpotType.LARGE;
        return SpotType.GENERAL;
    }
}
