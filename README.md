# 투설이 (Tusori) Backend

모의 주식 투자 서비스의 Spring Boot 백엔드입니다. 기존 React 클라이언트의 API 경로를 유지하면서 인증, 시세 조회, 매매 및 투자 내역 관리를 Java 기반으로 재구현했습니다.

## 기술 스택

Java 17 · Spring Boot 3.4.1 · Spring Data JPA · MySQL 8.0 · Gradle 8.12 · Docker · GitHub Actions

## 주요 기능

- 카카오 로그인 및 JWT 인증
- 한국투자증권 REST/WebSocket 시세 조회
- 시장별 업종 및 종목 조회, 기업 정보와 투자지표 비교
- 매수·매도, 가용 투자금 및 보유자산 관리
- 관심종목, 체결 알림 및 투자 초기화

매매는 서버에서 조회한 시세를 기준으로 처리합니다. 사용자 단위 비관적 잠금과 DB 트랜잭션으로 잔액, 보유수량, 거래 내역 및 알림을 함께 반영합니다. 주문 시 선택적으로 `Idempotency-Key` 헤더를 전달하면 같은 사용자·키의 동일 주문을 재체결하지 않고 기존 결과를 반환합니다. 초기화 시 거래 기록과 요청 키가 삭제됩니다.

## 실행

Docker 및 Docker Compose v2가 필요합니다.

```bash
cp .env.example .env
```

`.env`에 DB_PASSWORD, MYSQL_ROOT_PASSWORD, JWT_SECRET을 설정합니다. JWT 비밀키는 32바이트 이상이어야 합니다. 예를 들어 `openssl rand -hex 32`로 각각 다른 값을 생성할 수 있습니다. 실제 비밀키는 저장소에 올리지 않습니다.

```bash
docker compose up --build -d --wait
curl http://localhost:8080/actuator/health
docker compose logs -f api
```

API는 로컬 8080번 포트에서 제공됩니다. MySQL은 내부 컨테이너 네트워크로 연결되며 데이터는 볼륨에 저장됩니다.

```bash
docker compose down
```

데이터를 유지한 채 종료합니다. `down -v`는 DB 볼륨까지 삭제하므로 테스트 환경에서만 사용합니다. 기존 MySQL 볼륨의 비밀번호는 환경변수 변경만으로 갱신되지 않습니다.

## API

| Method | Path | 기능 |
| --- | --- | --- |
| POST | /springboot/user/kakao | 카카오 로그인 |
| GET | /springboot/stocks | 종목 조회 |
| GET | /springboot/stocks/{code}/quote | 종목 시세 |
| GET | /fastapi/home | 시장정보 |
| GET | /fastapi/home/user | 사용자 홈 |
| GET | /fastapi/sic | 시장별 업종 |
| GET | /fastapi/sic/{sector} | 업종 종목 |
| GET | /fastapi/sic/{sector}/{name} | 종목 상세 |
| POST / DELETE | /fastapi/sic/{sector}/{code} | 관심종목 관리 |
| POST | /springboot/sic/buy?code={code} | 매수 |
| POST | /springboot/sic/sell?code={code} | 매도 |
| GET | /fastapi/mypage | 투자내역 |
| GET | /springboot/notification/history | 체결 알림 |
| PATCH | /springboot/notification/{id}/read | 알림 읽음 |
| DELETE | /springboot/user | 투자 초기화 |

개인화 API는 `Authorization: Bearer <token>`을 요구합니다. 주문 본문은 `{"price":100000,"amount":2}` 형식이며 클라이언트 가격은 체결가로 사용하지 않습니다. `/fastapi`는 이전 클라이언트 호환용 경로이며 해당 요청도 Spring Boot가 처리합니다.

## 데이터 및 외부 API 설정

카카오, 한국투자증권, 공공데이터포털 API 자격 증명은 별도로 발급받아 환경변수로 설정합니다. CORS 허용 주소는 `CORS_ALLOWED_ORIGINS`에 쉼표로 구분해 지정합니다.

상장 종목 및 일별 시세는 선택적 시작 시 등록 기능을 사용합니다. `STOCK_IMPORT_ENABLED`, `STOCK_IMPORT_DATE`, `STOCK_IMPORT_PAGE`, `STOCK_IMPORT_SIZE` 및 `SECTOR_IMPORT_ENABLED`, `SECTOR_IMPORT_DATE`, `SECTOR_PROFILE_FILE` 설정으로 제어합니다. 기업 개요 파일은 다음 헤더를 가진 UTF-8 TSV입니다.

```text
code	industry	listingDate	settleMonth	representative	homePage	region
```

컨테이너에서 등록하려면 Compose override에 해당 환경변수와 읽기 전용 TSV 볼륨을 추가합니다. 시세와 기업 개요를 등록하지 않으면 업종 목록이 비어 있을 수 있습니다. 미제공 투자지표는 임의의 값으로 채우지 않습니다.

## 테스트

```bash
gradle test --no-daemon
```

로컬 테스트에는 별도 MySQL 테스트 DB와 DB_URL, DB_USERNAME, DB_PASSWORD 설정이 필요합니다. 운영 DB를 연결하지 않습니다.

GitHub Actions에서는 MySQL 서비스 컨테이너로 전체 Gradle 테스트를 수행한 후 Docker 이미지를 빌드하고 Compose 실행, DB 포함 헬스체크, 업종 조회 및 인증 없는 접근 차단을 검증합니다. 외부 API는 테스트에서 모의 응답으로 대체합니다.

현재 구성은 로컬 실행 및 CI 검증용입니다. 실제 운영 배포에는 외부 API 실연동, TLS 리버스 프록시, 운영 비밀키 관리, 데이터베이스 마이그레이션 및 백업 정책이 추가로 필요합니다.
