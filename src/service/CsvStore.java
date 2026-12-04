package service;

import model.DieselEngineMountable;
import model.Driver;
import model.ParkingRecord;
import model.ParkingSpot;
import model.Pass;
import model.Truck;
import model.Vehicle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

// CSV 파일 저장·불러오기 담당 (프로그램을 껐다 켜도 기록과 정기권이 남도록)
public class CsvStore
{
    private static final String RECORD_HEADER =
            "id,plate,type,spotCode,inTime,outTime,fee,diesel,loadKg,member,driverName,phone";
    private static final String PASS_HEADER = "plate,start,end";

    private final Path recordsFile;
    private final Path passesFile;

    public CsvStore(String folder)
    {
        Path dir = Path.of(folder);
        this.recordsFile = dir.resolve("records.csv");
        this.passesFile = dir.resolve("passes.csv");
    }

    // ===================== 저장 =====================

    // 입출차 기록 저장. 주차 중인 차는 요금 계산에 필요한 정보(디젤, 적재량, 회원)도 같이 저장
    public void saveRecords(List<ParkingRecord> records, ParkingLot lot) throws IOException
    {
        List<String> lines = new ArrayList<>();
        lines.add(RECORD_HEADER);
        for (ParkingRecord r : records)
        {
            boolean diesel = false;
            int loadKg = 0;
            boolean member = false;
            String driverName = "";
            String phone = "";

            if (r.isParking())
            {
                Vehicle v = lot.findByPlate(r.getPlate()).map(ParkingSpot::getVehicle).orElse(null);
                if (v != null)
                {
                    diesel = v instanceof DieselEngineMountable;
                    if (v instanceof Truck)
                    {
                        loadKg = ((Truck) v).getLoad();
                    }
                    Driver d = v.getDriver();
                    if (d != null)
                    {
                        member = d.isMember();
                        driverName = clean(d.getName());
                        phone = clean(d.getPhone());
                    }
                }
            }

            lines.add(r.getId() + "," + r.getPlate() + "," + r.getType() + "," + r.getSpotCode() + ","
                    + r.getInTime() + "," + (r.getOutTime() == null ? "" : r.getOutTime()) + ","
                    + r.getFee() + "," + diesel + "," + loadKg + "," + member + ","
                    + driverName + "," + phone);
        }
        write(recordsFile, lines);
    }

    // 정기권 저장
    public void savePasses(Collection<Pass> passes) throws IOException
    {
        List<String> lines = new ArrayList<>();
        lines.add(PASS_HEADER);
        for (Pass p : passes)
        {
            lines.add(p.getPlate() + "," + p.getStart() + "," + p.getEnd());
        }
        write(passesFile, lines);
    }

    // ===================== 불러오기 =====================

    // 파일의 한 줄을 쉼표로 나눈 목록들 (머리글 줄은 뺀다). 파일이 없으면 빈 목록
    public List<String[]> loadRecordRows() throws IOException
    {
        return read(recordsFile);
    }

    public List<String[]> loadPassRows() throws IOException
    {
        return read(passesFile);
    }

    // ===================== 내부 도우미 =====================

    private void write(Path file, List<String> lines) throws IOException
    {
        Files.createDirectories(file.getParent());
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private List<String[]> read(Path file) throws IOException
    {
        List<String[]> rows = new ArrayList<>();
        if (!Files.exists(file))
        {
            return rows;   // 처음 실행이면 파일이 없다
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++)   // 0번 줄은 머리글
        {
            if (!lines.get(i).isBlank())
            {
                rows.add(lines.get(i).split(",", -1));   // -1: 빈 칸도 유지
            }
        }
        return rows;
    }

    // 이름·연락처에 쉼표가 있으면 CSV 칸이 깨지므로 공백으로 바꾼다
    private String clean(String s)
    {
        return s == null ? "" : s.replace(",", " ");
    }
}