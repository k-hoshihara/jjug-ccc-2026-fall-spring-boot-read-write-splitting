package com.example.replica.api;

/**
 * 接続先の問い合わせ結果。
 *
 * @param mapper OR マッパーの名前
 * @param node 接続先。WRITER または READER
 */
public record NodeResponse(String mapper, String node) {}
