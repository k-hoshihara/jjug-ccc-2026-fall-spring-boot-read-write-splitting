-- レプリケーション用ユーザーとアプリ用ユーザーを作る
CREATE USER IF NOT EXISTS 'repl'@'%' IDENTIFIED BY 'repl';
GRANT REPLICATION SLAVE ON *.* TO 'repl'@'%';

CREATE USER IF NOT EXISTS 'app'@'%' IDENTIFIED BY 'app';
GRANT ALL PRIVILEGES ON sample.* TO 'app'@'%';
FLUSH PRIVILEGES;

-- 登録と更新のサンプル用テーブル
CREATE TABLE IF NOT EXISTS sample.item (
  id   BIGINT       PRIMARY KEY,
  name VARCHAR(100) NOT NULL
);
