
package backendtest;

import java.time.LocalDateTime;

import backend.FeeCalculator;

public class FeeCalculatorTest {

    public static void main(String[] args) {

        FeeCalculator calculator = new FeeCalculator();

        // 주차 시간별 예상 요금
        long[] minutes = {0, 29, 30, 31, 40, 41, 60, 120};
        long[] fees = {1000, 1000, 1000, 1500,
                       1500, 2000, 2500, 5500};

        // 1. 시간별 주차 요금 검사
        for (int i = 0; i < minutes.length; i++) {

            check(calculator.calculateFee(minutes[i])
                    == fees[i],
                    minutes[i] + "분 요금 "
                    + fees[i] + "원");
        }

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 2, 10, 0);

        // 2. 초 단위 버림 검사
        check(calculator.calculateMinutes(
                start,
                start.plusMinutes(30).plusSeconds(59))
                == 30,
                "30분 59초의 초 버림");

        // 3. 정상적인 시간 계산 검사
        check(calculator.calculateMinutes(
                start, start.plusMinutes(31)) == 31,
                "31분 시간 계산");

        // 4. 날짜가 바뀌는 경우 검사
        check(calculator.calculateMinutes(
                start, start.plusDays(1)) == 1440,
                "날짜가 바뀌는 시간 계산");

        // 5. 음수 주차 시간 검사
        try {
            calculator.calculateFee(-1);

            throw new AssertionError(
                    "음수 시간 검사 실패");

        } catch (IllegalArgumentException e) {
            System.out.println("음수 시간 거부 : PASS");
        }

        // 6. 출차 시각이 입차 시각보다 이전인 경우
        try {
            calculator.calculateMinutes(
                    start, start.minusSeconds(1));

            throw new AssertionError(
                    "역순 시각 검사 실패");

        } catch (IllegalArgumentException e) {
            System.out.println(
                    "입차보다 이전인 시각 거부 : PASS");
        }

        System.out.println(
                "전체 요금 계산 테스트 통과");
    }

    private static void check(boolean condition,
                              String name) {

        if (!condition) {
            throw new AssertionError(name + " 실패");
        }

        System.out.println(name + " : PASS");
    }
}
