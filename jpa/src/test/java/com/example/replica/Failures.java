package com.example.replica;

/** テストの出力用に、例外を短い文字列にする。 */
final class Failures {

    private Failures() {}

    static String describe(Throwable thrown) {
        if (thrown == null) {
            return "例外は発生しない";
        }
        Throwable current = thrown;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return thrown.getClass().getSimpleName() + " / " + String.valueOf(current.getMessage()).replace('\n', ' ');
    }
}
