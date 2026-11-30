package api;

/**
 * 입·출차 처리 중 업무 규칙 위반이나 처리 오류를 전달하는 예외 (명세서 8.1).
 * 예: 중복 입차, 만차, 미등록 차량 출차, 파일 저장 실패.
 * 프론트엔드는 getMessage()를 그대로 사용자에게 안내한다.
 */
public class ParkingException extends Exception {

    private static final long serialVersionUID = 1L;

    public ParkingException(String message) {
        super(message);
    }

    /** 파일 입출력 오류처럼 원인 예외가 있을 때 사용한다. */
    public ParkingException(String message, Throwable cause) {
        super(message, cause);
    }
}
