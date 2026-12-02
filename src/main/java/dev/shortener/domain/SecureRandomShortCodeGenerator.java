package dev.shortener.domain;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** 7-character Base62 codes from {@link SecureRandom}, uniformly distributed (D-01). */
@Component
public class SecureRandomShortCodeGenerator implements ShortCodeGenerator {

  private final SecureRandom random = new SecureRandom();

  @Override
  public String next() {
    char[] code = new char[ShortCode.LENGTH];
    for (int i = 0; i < code.length; i++) {
      // nextInt(bound) is unbiased, so every Base62 character is equally likely.
      code[i] = ShortCode.ALPHABET.charAt(random.nextInt(ShortCode.ALPHABET.length()));
    }
    return new String(code);
  }
}
