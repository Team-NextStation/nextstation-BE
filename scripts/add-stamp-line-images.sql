-- 스탬프/노선 이미지(#56) 도입에 따른 dev DB 마이그레이션
--
-- ddl-auto가 validate(또는 로컬이 아닌 공유 DB)인 환경에서는 컬럼이 없으면
-- 엔티티 매핑이 깨지므로, 코드 배포 "전"에 이 스크립트를 먼저 실행해야 한다.
-- 전부 nullable 컬럼이라 기존 행은 값 없이(NULL) 그대로 유지된다.

-- 1) 대상 건수 확인
SELECT COUNT(*) AS total_line_count FROM line;
SELECT COUNT(*) AS total_station_count FROM station;

-- 2) 컬럼 추가
ALTER TABLE line
    ADD COLUMN icon_image_url VARCHAR(255) NULL,
    ADD COLUMN disabled_stamp_image_url VARCHAR(255) NULL,
    ADD COLUMN badge_label VARCHAR(255) NULL,
    ADD COLUMN dark_color VARCHAR(255) NULL,
    ADD COLUMN light_color VARCHAR(255) NULL;

ALTER TABLE station
    ADD COLUMN image_url VARCHAR(255) NULL;

-- 3) 컬럼 추가 결과 확인
SELECT id, code, name, icon_image_url, disabled_stamp_image_url, badge_label, dark_color, light_color
FROM line;

SELECT id, name, image_url FROM station LIMIT 20;

-- 4) 백필(실제 이미지 URL 값 채우기)은 별도 스크립트로 진행한다.
--    예시:
-- UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/{stationId}.svg' WHERE id = {stationId};
-- UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/{code}.svg',
--                 disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/{code}.svg',
--                 badge_label = '{label}', dark_color = '#RRGGBB', light_color = '#RRGGBB'
-- WHERE id = {lineId};
