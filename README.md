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

## AWS 배포 구성

`feature/aws-deploy`에서는 서울 리전의 ECR, EC2, Systems Manager를 대상으로 수동 실행하는 배포 워크플로를 제공합니다. 리소스를 자동 생성하거나 운영 배포를 완료했다는 뜻은 아닙니다.

1. ECR에 비공개 저장소 `tusori-backend`를 생성합니다. 이미지 태그 불변 설정 및 수명 주기 정책을 권장합니다.
2. x86_64 Linux EC2에 Docker Engine, Compose v2, AWS CLI v2, curl, SSM Agent를 준비합니다. 인스턴스 역할에는 AmazonSSMManagedInstanceCore 및 해당 ECR 저장소 읽기 권한을 부여합니다. SSM 및 ECR로 HTTPS 통신이 가능해야 합니다. 8080과 3306은 인터넷에 개방하지 않습니다.
3. EC2의 `/opt/tusori/.env`에 위 실행 절차의 환경변수를 설정하고 root 소유, 권한 600으로 관리합니다. 데이터 등록에 TSV가 필요하면 읽기 전용 볼륨을 별도로 구성합니다.
4. IAM에 GitHub OIDC 공급자(`https://token.actions.githubusercontent.com`, audience `sts.amazonaws.com`) 및 배포 역할을 생성합니다. 신뢰 정책의 sub를 `repo:yy2013396/Tusori_backend:ref:refs/heads/main`으로 제한합니다. 배포 역할에는 대상 ECR 저장소 이미지 푸시, ECR 인증 토큰, 지정 EC2 및 AWS-RunShellScript 문서에 대한 SendCommand, GetCommandInvocation 권한을 부여합니다. EC2에 관리자 명령을 수행할 수 있는 역할이므로 접근 범위를 최소화합니다.
5. GitHub Settings → Secrets and variables → Actions → Variables에 AWS_ROLE_ARN, AWS_INSTANCE_ID를 등록합니다. 필요 시 AWS_REGION, AWS_ECR_REPOSITORY를 변경합니다. 기본값은 서울 리전과 tusori-backend입니다.
6. main의 test 워크플로가 성공한 후 Actions → deploy-aws → Run workflow를 실행합니다. ECR에 커밋별 이미지가 등록되고 SSM을 통해 EC2에서 컨테이너를 기동합니다.

백엔드는 EC2의 루프백 8080 포트에만 바인딩합니다. SSM 포트 포워딩으로 로컬에서 접속할 수 있습니다.

```bash
aws ssm start-session --region ap-northeast-2 --target <instance-id> \
  --document-name AWS-StartPortForwardingSession \
  --parameters '{"portNumber":["8080"],"localPortNumber":["8080"]}'
curl http://localhost:8080/actuator/health
```

AWS CLI 및 Session Manager 플러그인, 사용자 세션 권한이 필요합니다. 외부 공개 URL은 도메인과 HTTPS 리버스 프록시를 별도 설정한 뒤 사용합니다. 배포 실패 시 자동 롤백은 제공하지 않으며, DB 볼륨은 삭제하지 않습니다. EC2, EBS, ECR, 네트워크에 비용이 발생할 수 있습니다.
