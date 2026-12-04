package service;

import java.io.IOException;
import dto.*;
import exception.DuplicateVehicleException;
import exception.InvalidInputException;
import exception.ParkingException;
import exception.ParkingFullException;
import exception.VehicleNotFoundException;
import exception.PassException;

import model.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Comparator;
import java.util.TreeMap;

// 화면이 부르는 ParkingService의 실제 구현
// 요청을 받아서 담당 클래스(ParkingLot, FeeCalculator)에 일을 넘긴다
public class ParkingServiceImpl implements ParkingService
{
    private static final String PLATE_PATTERN = "^\\d{2,3}[가-힣]\\d{4}$";
    private static final int MAX_LOAD_KG = 30000;

    private final Clock clock;                       //현재 시각(테스트에서 고정 가능)

    private final ParkingLot lot = new ParkingLot();  // 주차면 72칸
    private final FeeCalculator feeCalculator = new FeeCalculator();
    private final List<ParkingRecord> records = new ArrayList<>(); // 입출차 기록(메모리)
    private final Map<String, Pass> passes = new HashMap<>();     // 정기권 (차량번호 -> 정기권)
    private int nextRecordId = 1;

    private final CsvStore store;    // null이면 저장 안 함 (테스트용)

    // 실제 프로그램: data 폴더에 저장하고, 시작할 때 불러온다
    public ParkingServiceImpl()
    {
        this(Clock.systemDefaultZone(), new CsvStore("data"));
    }

    // 테스트용: 파일 저장 없이 메모리만 사용
    public ParkingServiceImpl(Clock clock)
    {
        this(clock, null);
    }

    public ParkingServiceImpl(Clock clock, CsvStore store)
    {
        this.clock = clock;
        this.store = store;
        load();
    }




    // ==================== 입출차 ===========================================

    @Override
    public EntryResult enter(EntryRequest request)  throws ParkingException
    {
        // 1. 입력 검사
        if (request == null || request.type() == null)
        {
            throw new InvalidInputException("차종을 선택해 주세요.");
        }
        String plate = normalize(request.plate());;
        if (!plate.matches(PLATE_PATTERN))
        {
            throw new InvalidInputException("차량번호 형식이 올바르지 않습니다. (예: 12가3456)");
        }
        if (request.loadKg() < 0 || request.loadKg() > MAX_LOAD_KG)
        {
            throw new InvalidInputException("적재량은 0~30,000kg 사이로 입력해 주세요.");
        }

        // 2. 중복 입차 검사
        if (lot.findByPlate(plate).isPresent())
        {
            throw new DuplicateVehicleException("이미 주차 중인 차량입니다: " + plate);
        }

        // 3. 차량 객체 만들기 (차종에 맞는 자식 클래스)
        LocalDateTime now = now();
        Vehicle vehicle = createVehicle(request);
        vehicle.setPlate(plate);
        vehicle.setEntryTime(now);
        vehicle.setDriver(new Driver(request.driverName(), request.phone(), request.member()));

        // 4. 주차면 배정 (차종별 우선 면 -> 대체 면)
        ParkingSpot spot = lot.allocate(vehicle);
        if (spot == null)
        {
            throw new ParkingFullException(spotNames(vehicle.getPreferredSpotTypes()) + " 주차면이 모두 찼습니다.");
        }
        boolean fallback = spot.getType() != vehicle.getPreferredSpotTypes().get(0);

        // 5. 일차 기록 저장
        records.add(new ParkingRecord(nextRecordId++, plate, vehicle.getType(), spot.getCode(),now));
        save();

        return new EntryResult(plate, spot.getCode(), spot.getType(), fallback,now);
    }

    @Override
    public Receipt exit(String plate) throws ParkingException {
        String p = normalize(plate);
        ParkingSpot spot = lot.findByPlate(p)
                .orElseThrow(() -> new VehicleNotFoundException("주차 중인 차량이 아닙니다: "+ p));
        Vehicle vehicle = spot.getVehicle();
        LocalDateTime out = now();

        // 1. 정기권 확인 -> 2. 요금 계산
        FeeDetail fee = feeCalculator.calculate(vehicle, out, isPassValid(p,out.toLocalDate()));

        // 3. 칸 비우기
        lot.release(p);

        // 4. 기록에 출차 시각, 요금 남기기
        for(ParkingRecord r : records)
        {
            if (r.getPlate().equals(p) && r.isParking())
            {
                r.checkOut(out,fee.finalFee());
                break;
            }
        }
        save();

        // 5. 영수증
        return new Receipt(p, spot.getCode(), vehicle.getEntryTime(), out,fee.minutes()
                ,fee.baseFee(), fee.surchargeAmount(), fee.surchargeReasons(),fee.discountAmount()
                ,fee.discountReason(),fee.passApplied(), fee.finalFee());
    }

    @Override
    public int estimateFee(String plate) throws ParkingException
    {
        String p = normalize(plate);
        ParkingSpot spot = lot.findByPlate(p)
                .orElseThrow(() -> new VehicleNotFoundException("주차 중인 차량이 아닙니다: " +p));
        LocalDateTime now = now();
        // 계산만 하고 상태는 바꾸지 않는다
        return feeCalculator.calculate(spot.getVehicle(), now, isPassValid(p,now.toLocalDate())).finalFee();
    }

    // =========================== 현황 =========================================

    @Override
    public List<String> getFloors()
    {
        return lot.getFloors();
    }

    @Override
    public List<SpotStatus> getFloorStatus(String floor)
    {
        List<SpotStatus> result = new ArrayList<>();
        for (ParkingSpot s : lot.getSpotsOn(floor))
        {
            Vehicle v = s.getVehicle();
            result.add(new SpotStatus(s.getCode(),s.getFloor(), s.getZone(), s.getNumber(), s.getType(),
                    v == null ? null : v.getPlate(),
                    v == null ? null : v.getType(),
                    v == null ? null : v.getEntryTime()));
        }
        return result;
    }

    @Override
    public Map<SpotType, Integer> getEmptyCounts()
    {
        Map<SpotType, Integer> counts = new EnumMap<>(SpotType.class);
        for (SpotType t : SpotType.values())
        {
            counts.put(t, lot.countEmpty(t));
        }
        return counts;
    }

    // ======================= 정기권  ============================

    @Override
    public Pass registerPass(String plate, LocalDate start, int months) throws ParkingException
    {
        String p = normalize(plate);
        checkPlate(p);
        checkMonths(months);
        if (start == null)
        {
            start = today();
        }
        // 아직 끝나지 않은 정기권이 있으면 새로 등록하지 않는다 (연장을 써야 함)
        Pass old = passes.get(p);
        if (old != null && !old.getEnd().isBefore(start))
        {
            throw new PassException("이미 정기권이 있습니다: " + p + " (만료일 " + old.getEnd() + ")");
        }

        // 예: 12/1부터 1개월 -> 12/31까지
        Pass pass = new Pass(p, start, start.plusMonths(months).minusDays(1));
        passes.put(p, pass);
        save();
        return pass;
    }

    @Override
    public Pass extendPass(String plate, int months) throws ParkingException
    {
        String p = normalize(plate);
        checkMonths(months);
        Pass pass = passes.get(p);
        if (pass == null)
        {
            throw new PassException("등록된 정기권이 없습니다: "+ p);
        }
        pass.extend(months);
        save();
        return pass;
    }

    @Override
    public List<Pass> getPasses()
    {
        List<Pass> result = new ArrayList<>(passes.values());
        result.sort(Comparator.comparing(Pass::getEnd)); // 만료일 빠른 순
        return result;
    }

    @Override
    public List<Pass> getExpiringPasses(int withinDays) {
        LocalDate today = today();
        LocalDate limit = today.plusDays(withinDays);
        List<Pass> result = new ArrayList<>();
        for (Pass pass : getPasses()) {
            // 오늘 ~ N일 뒤 사이에 끝나는 정기권
            if (!pass.getEnd().isBefore(today) && !pass.getEnd().isAfter(limit)) {
                result.add(pass);
            }
        }
        return result;
    }

    // ======================= 기록  ====================================

    @Override
    public List<ParkingRecord> searchRecords(RecordQuery query)
    {
        List<ParkingRecord> result = new ArrayList<>();
        for(ParkingRecord r : records)
        {
            if (matches(r, query))
            {
                result.add(r);
            }
        }
        result.sort(Comparator.comparing(ParkingRecord::getInTime).reversed());

        return result;
    }

    // ====================== 통계  ============================================

    // 날짜별 매출 (출차한 날 기준) 매출이 없는 날도 0으로 넣는다.
    @Override
    public Map<LocalDate, Integer> getDailySales(LocalDate from, LocalDate to)
    {
        Map<LocalDate, Integer> sales = new TreeMap<>(); // 날짜 순으로 정렬됨
        for(LocalDate d = from; !d.isAfter(to); d = d.plusDays(1))
        {
            sales.put(d,0);
        }
        for (ParkingRecord r : records)
        {
            if (isPaidBetween(r, from, to))
            {
                LocalDate day = r.getOutTime().toLocalDate();
                sales.put(day, sales.get(day) + r.getFee());
            }
        }
        return sales;
    }

    // 차종별 매출(출차한 날 기준)
    @Override
    public Map<VehicleType, Integer> getSalesByType(LocalDate from, LocalDate to)
    {
        Map<VehicleType, Integer> sales = new EnumMap<>(VehicleType.class);
        for(VehicleType t: VehicleType.values())
        {
            sales.put(t,0);
        }
        for(ParkingRecord r: records)
        {
            if (isPaidBetween(r,from,to))
            {
                sales.put(r.getType(), sales.get(r.getType()) + r.getFee());
            }
        }
        return sales;
    }

    // 시간대별 일자 수 : [0] = 0시대 , [13] = 13시대 ....
    @Override
    public int[] getHourlyEntries(LocalDate date)
    {
        int[] counts = new int[24];
        for(ParkingRecord r: records)
        {
            if (r.getInTime().toLocalDate().equals(date))
            {
                counts[r.getInTime().getHour()]++;
            }
        }
        return counts;
    }

    // ========== 내부 도우미 ========================
    private LocalDateTime now()
    {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private String normalize(String plate)
    {
        return plate == null ? "" : plate.trim();
    }

    // 차종 + 디젤 여부 알맞은 차량 객체 만들기
    private Vehicle createVehicle(EntryRequest r) {
        switch (r.type()) {
            case COMPACT:
                return new CompactCar();
            case ELECTRIC:
                return new ElectricCar();
            case TRUCK:
                return new Truck(r.loadKg());
            case CAR:
            default:
                return r.diesel() ? new DieselCar() : new Car();
        }
    }
        private boolean isPassValid(String plate, LocalDate date)
        {
            Pass pass = passes.get(plate);
            return pass != null && pass.isValidOn(date);
        }

        // 예: [COMPACT, GENERAL] -> "경차 일반"
        private String spotNames(List<SpotType> types) {
            List<String> names = new ArrayList<>();
            for (SpotType t : types) {
                switch (t) {
                    case GENERAL:
                        names.add("일반");
                        break;
                    case LARGE:
                        names.add("대형");
                        break;
                    case COMPACT: names.add("경차");
                        break;
                    case EV:
                        names.add("전기차");
                        break;
                }
            }
            return String.join("·",names);

    }


    private LocalDate today()
    {
        return LocalDate.now(clock);
    }

    private void checkPlate(String plate) throws InvalidInputException
    {
        if (!plate.matches(PLATE_PATTERN))
        {
            throw new InvalidInputException("차량번호 형식이 올바르지 않습니다. (예: 12가3456)");
        }
    }

    private void checkMonths(int months) throws InvalidInputException
    {
        if (months < 1 || months > 12)
        {
            throw new InvalidInputException("정기권 기간은 1~12개월로 입력해 주세요.");
        }
    }

    // 검색 조건에 맞는 기록인지 (조건이 비어 있으면 그 조건은 통과)
    private boolean matches(ParkingRecord r, RecordQuery q)
    {
        if (q == null)
        {
            return true;
        }
        if (q.plateContains() != null && !q.plateContains().isBlank()
               && !r.getPlate().contains(q.plateContains().trim()))
        {
            return false;
        }
        LocalDate inDate = r.getInTime().toLocalDate();
        if(q.from() != null && inDate.isBefore(q.from()))
        {
            return false;
        }
        if (q.to() != null && inDate.isAfter(q.to()))
        {
            return false;
        }
        if (q.type() != null && r.getType() !=q.type())
        {
            return false;
        }
        return true;
    }
    // 기간 안에 출차(결제)한 기록인지
    private boolean isPaidBetween(ParkingRecord r, LocalDate from, LocalDate to)
    {
        if (r.isParking())
        {
            return false; // 아직 안 나간 차는 매출 없음
        }
        LocalDate day = r.getOutTime().toLocalDate();
        return !day.isBefore(from) && !day.isAfter(to);
    }

    // ===================== CSV 저장·복원 =====================

    // 지금 상태를 파일에 저장 (실패해도 프로그램은 계속 동작)
    private void save()
    {
        if (store == null)
        {
            return;
        }
        try
        {
            store.saveRecords(records, lot);
            store.savePasses(passes.values());
        }
        catch (IOException e)
        {
            System.err.println("저장 실패: " + e.getMessage());
        }
    }

    // 프로그램 시작 때 파일에서 기록·정기권을 읽고, 주차 중인 차는 원래 칸에 다시 세운다
    private void load()
    {
        if (store == null)
        {
            return;
        }
        try
        {
            // 1. 정기권: plate,start,end
            for (String[] c : store.loadPassRows())
            {
                passes.put(c[0], new Pass(c[0], LocalDate.parse(c[1]), LocalDate.parse(c[2])));
            }

            // 2. 기록: id,plate,type,spotCode,inTime,outTime,fee,diesel,loadKg,member,driverName,phone
            for (String[] c : store.loadRecordRows())
            {
                int id = Integer.parseInt(c[0]);
                String plate = c[1];
                VehicleType type = VehicleType.valueOf(c[2]);
                String spotCode = c[3];
                LocalDateTime inTime = LocalDateTime.parse(c[4]);

                ParkingRecord r = new ParkingRecord(id, plate, type, spotCode, inTime);
                if (!c[5].isEmpty())
                {
                    r.checkOut(LocalDateTime.parse(c[5]), Integer.parseInt(c[6]));   // 이미 나간 차
                }
                else
                {
                    // 아직 주차 중인 차: 차량 객체를 다시 만들어 원래 칸에 세운다
                    EntryRequest req = new EntryRequest(plate, type, Boolean.parseBoolean(c[7]),
                            0, Integer.parseInt(c[8]), c[10], c[11], Boolean.parseBoolean(c[9]));
                    Vehicle v = createVehicle(req);
                    v.setPlate(plate);
                    v.setEntryTime(inTime);
                    v.setDriver(new Driver(req.driverName(), req.phone(), req.member()));
                    lot.occupyAt(spotCode, v);
                }
                records.add(r);
                nextRecordId = Math.max(nextRecordId, id + 1);
            }
        }
        catch (IOException | RuntimeException e)
        {
            System.err.println("불러오기 실패: " + e.getMessage());
        }
    }

}