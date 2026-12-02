package dev.shortener.domain;

import java.util.regex.Pattern;

/** Short-code format: exactly 7 case-sensitive Base62 characters (D-01, matches the V1 CHECK). */
public final class ShortCode {

  public static final int LENGTH = 7;
  public static final String ALPHABET =
      "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

  private static final Pattern FORMAT = Pattern.compile("[0-9A-Za-z]{" + LENGTH + "}");

  private ShortCode() {}

  /** True if the value could be a short code. Used to reject malformed codes without I/O (D-21). */
  public static boolean isWellFormed(String value) {
    return value != null && FORMAT.matcher(value).matches();
  }
}
