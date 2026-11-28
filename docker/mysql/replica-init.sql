-- レプリカ側にもアプリ用ユーザーを作る
-- レプリケーションはこの初期化より後の位置から開始するため、ここで個別に作成する
CREATE USER IF NOT EXISTS 'app'@'%' IDENTIFIED BY 'app';
GRANT ALL PRIVILEGES ON sample.* TO 'app'@'%';
FLUSH PRIVILEGES;

-- レプリケーションはこの初期化より後の位置から開始するため、テーブルもここで作る
CREATE TABLE IF NOT EXISTS sample.item (
  id   BIGINT       PRIMARY KEY,
  name VARCHAR(100) NOT NULL
);
