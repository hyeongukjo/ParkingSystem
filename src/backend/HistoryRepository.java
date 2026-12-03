package backend;


import java.nio.file.StandardOpenOption;
import api.Receipt;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 주차 상태 및 출차 기록의 파일 저장을 담당하는 클래스
 */
public class HistoryRepository {

    private static final String STATE_HEADER =
            "slotId,plate,type,entryTime";
    
    private static final String HISTORY_HEADER =
            "plate,type,slotId,entryTime,exitTime,durationMinutes,fee";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss");

    private final Path historyPath;
    private final Path statePath;

    public HistoryRepository(Path directory) {

        Path base = directory.toAbsolutePath().normalize();

        historyPath = base.resolve("parking_history.csv");
        statePath = base.resolve("parking_state.csv");
    }

    // 복원 기능 구현 전에는 기존 데이터의 덮어쓰기를 방지
    public boolean isFreshStorage() {
        return Files.notExists(statePath)
                && Files.notExists(historyPath);
    }

    // 현재 주차 중인 차량 전체를 CSV 파일에 저장
    public void saveState(List<ParkingSlot> slots)
            throws IOException {

        StringBuilder csv =
                new StringBuilder(STATE_HEADER).append('\n');

        for (ParkingSlot slot : slots) {

            // 빈 주차 공간은 저장하지 않음
            if (!slot.isOccupied()) {
                continue;
            }

            Vehicle vehicle = slot.getVehicle();

            csv.append(slot.getSlotId()).append(',')
               .append(vehicle.getPlate()).append(',')
               .append(vehicle.getType().name()).append(',')
               .append(vehicle.getEntryTime()
                       .format(TIME_FORMAT)).append('\n');
        }

        replaceFile(statePath,
                csv.toString().getBytes(StandardCharsets.UTF_8));
    }
    

 // 출차 기록과 변경된 주차 상태를 함께 저장
 public void saveExit(Receipt receipt,
                      List<ParkingSlot> slots)
         throws IOException {

     // 저장 실패에 대비하여 기존 출차 기록 백업
     byte[] previous = Files.notExists(historyPath)
             ? null : Files.readAllBytes(historyPath);

     StringBuilder csv = new StringBuilder();

     // 파일이 없거나 비어 있는 경우에만 헤더 추가
     if (previous == null || previous.length == 0) {
         csv.append(HISTORY_HEADER).append('\n');
     }

     // 출차 결과를 CSV 형식으로 변환
     csv.append(receipt.getPlate()).append(',')
        .append(receipt.getType().name()).append(',')
        .append(receipt.getSlotId()).append(',')
        .append(receipt.getEntryTime()
                .format(TIME_FORMAT)).append(',')
        .append(receipt.getExitTime()
                .format(TIME_FORMAT)).append(',')
        .append(receipt.getDurationMinutes()).append(',')
        .append(receipt.getFee()).append('\n');

     try {

         // 기존 출차 기록 뒤에 새로운 기록 추가
         Files.writeString(historyPath, csv,
                 StandardCharsets.UTF_8,
                 StandardOpenOption.CREATE,
                 StandardOpenOption.APPEND);

         // 출차 후의 현재 주차 상태 저장
         saveState(slots);

     } catch (IOException e) {

         // 저장 실패 시 기존 출차 기록 복구
         try {

             if (previous == null) {
                 Files.deleteIfExists(historyPath);

             } else {
                 replaceFile(historyPath, previous);
             }

         } catch (IOException rollbackError) {

             // 복구 과정에서 발생한 오류도 함께 전달
             e.addSuppressed(rollbackError);
         }

         throw e;
     }
 }


    // 임시 파일에 먼저 저장한 뒤 기존 파일을 교체
    private void replaceFile(Path target, byte[] data)
            throws IOException {

        Path temp = Files.createTempFile(
                target.getParent(), "parking-", ".tmp");

        try {
            Files.write(temp, data);

            Files.move(temp, target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);

        } catch (IOException e) {

            try {
                Files.deleteIfExists(temp);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }

            throw e;
        }
    }
}

