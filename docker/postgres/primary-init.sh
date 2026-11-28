#!/bin/bash
# レプリケーション接続を許可する
# このスクリプトの実行後にエントリポイントがサーバを起動し直すため、設定が反映される
set -e

cat >> "$PGDATA/pg_hba.conf" <<'HBA'
host replication all all trust
host all         all all trust
HBA

# 登録と更新のサンプル用テーブル
# レプリカは pg_basebackup でこの状態を複製するため、レプリカ側の作成は不要
psql -v ON_ERROR_STOP=1 -U postgres -d "$POSTGRES_DB" <<'SQL'
CREATE TABLE IF NOT EXISTS item (
  id   BIGINT       PRIMARY KEY,
  name VARCHAR(100) NOT NULL
);
SQL
