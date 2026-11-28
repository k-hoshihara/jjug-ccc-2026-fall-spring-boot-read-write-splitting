package com.example.replica.api;

/**
 * 登録または更新の結果。
 *
 * @param mapper OR マッパーの名前
 * @param outcome 発生した例外の名前。発生しなければその旨
 * @param storedName Writer 側に残っている名前。書き込みが成立しなければ null
 */
public record UpsertResponse(String mapper, String outcome, String storedName) {}
