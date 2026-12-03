
package backend;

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

