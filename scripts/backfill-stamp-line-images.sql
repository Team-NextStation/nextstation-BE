-- 스탬프/노선 이미지(#56) 백필 — dev DB
-- add-stamp-line-images.sql(DDL) 실행 후에 돌릴 것. 로컬 DB 현재 값 기준으로 생성됨.

-- 1) line: 수도권 1~9호선만 아이콘/비활성스탬프/배지/색상 값 존재
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_1.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_1.svg', badge_label = '1', dark_color = '#7ba1ff', light_color = '#d7e7ff' WHERE id = 1;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_2.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_2.svg', badge_label = '2', dark_color = '#73bf7d', light_color = '#e6fce9' WHERE id = 2;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_3.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_3.svg', badge_label = '3', dark_color = '#f78b69', light_color = '#ffe8ca' WHERE id = 3;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_4.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_4.svg', badge_label = '4', dark_color = '#68b8ea', light_color = '#d7f4ff' WHERE id = 4;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_5.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_5.svg', badge_label = '5', dark_color = '#9898ed', light_color = '#ebe9ff' WHERE id = 5;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_6.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_6.svg', badge_label = '6', dark_color = '#ed8a72', light_color = '#fcdbd4' WHERE id = 6;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_7.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_7.svg', badge_label = '7', dark_color = '#83ab73', light_color = '#e4ffc7' WHERE id = 7;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_8.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_8.svg', badge_label = '8', dark_color = '#ea92d1', light_color = '#fce3f4' WHERE id = 8;
UPDATE line SET icon_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/icon/LINE_9.svg', disabled_stamp_image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/lines/disabled-stamp/LINE_9.svg', badge_label = '9', dark_color = '#bfb85e', light_color = '#fffdd2' WHERE id = 9;

-- 2) station: 스탬프 이미지 (이미지가 준비된 역만)
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/9.svg' WHERE id = 9;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/23.svg' WHERE id = 23;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/26.svg' WHERE id = 26;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/27.svg' WHERE id = 27;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/32.svg' WHERE id = 32;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/46.svg' WHERE id = 46;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/54.svg' WHERE id = 54;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/55.svg' WHERE id = 55;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/58.svg' WHERE id = 58;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/78.svg' WHERE id = 78;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/85.svg' WHERE id = 85;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/86.svg' WHERE id = 86;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/95.svg' WHERE id = 95;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/107.svg' WHERE id = 107;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/108.svg' WHERE id = 108;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/109.svg' WHERE id = 109;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/116.svg' WHERE id = 116;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/123.svg' WHERE id = 123;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/162.svg' WHERE id = 162;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/164.svg' WHERE id = 164;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/167.svg' WHERE id = 167;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/172.svg' WHERE id = 172;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/176.svg' WHERE id = 176;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/180.svg' WHERE id = 180;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/194.svg' WHERE id = 194;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/197.svg' WHERE id = 197;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/202.svg' WHERE id = 202;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/203.svg' WHERE id = 203;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/206.svg' WHERE id = 206;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/210.svg' WHERE id = 210;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/215.svg' WHERE id = 215;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/216.svg' WHERE id = 216;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/218.svg' WHERE id = 218;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/227.svg' WHERE id = 227;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/232.svg' WHERE id = 232;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/236.svg' WHERE id = 236;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/239.svg' WHERE id = 239;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/244.svg' WHERE id = 244;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/252.svg' WHERE id = 252;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/255.svg' WHERE id = 255;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/256.svg' WHERE id = 256;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/259.svg' WHERE id = 259;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/264.svg' WHERE id = 264;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/277.svg' WHERE id = 277;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/288.svg' WHERE id = 288;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/293.svg' WHERE id = 293;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/294.svg' WHERE id = 294;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/295.svg' WHERE id = 295;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/307.svg' WHERE id = 307;
UPDATE station SET image_url = 'https://nextstation-images.s3.ap-northeast-2.amazonaws.com/images/static/stamps/308.svg' WHERE id = 308;
