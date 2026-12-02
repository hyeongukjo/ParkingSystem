
package backend;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 주차 시간과 주차 요금을 계산하는 클래스
 */
public class FeeCalculator {

    private static final long BASE_MINUTES = 30;
    private static final long BASE_FEE = 1000;
    private static final long EXTRA_MINUTES = 10;
    private static final long EXTRA_FEE = 500;

    // 입차 시각과 기준 시각의 차이를 분 단위로 계산
    public long calculateMinutes(LocalDateTime entryTime,
                                 LocalDateTime endTime) {

        // 기준 시각이 입차 시각보다 이전이면 오류 처리
        if (endTime.isBefore(entryTime)) {
            throw new IllegalArgumentException(
                    "기준 시각이 입차 시각보다 이전입니다.");
        }

        return Duration.between(entryTime, endTime).toMinutes();
    }

    // 주차 시간을 기준으로 요금 계산
    public long calculateFee(long durationMinutes) {

        if (durationMinutes < 0) {
            throw new IllegalArgumentException(
                    "주차 시간은 음수일 수 없습니다.");
        }

        // 기본시간 이내에는 기본요금만 적용
        if (durationMinutes <= BASE_MINUTES) {
            return BASE_FEE;
        }

        // 기본시간을 초과한 주차 시간
        long extraTime = durationMinutes - BASE_MINUTES;

        // 추가요금 부과 횟수 계산 (10분 미만 올림)
        long extraUnits = (extraTime - 1) / EXTRA_MINUTES + 1;

        // 기본요금과 추가요금을 합산
        return Math.addExact(BASE_FEE,
                Math.multiplyExact(extraUnits, EXTRA_FEE));
    }
}
