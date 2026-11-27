package messages;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code MessagesFile} reads a Play message file ({@code conf/messages.*}, or the {@code messages.default} of Play) the
 * way Play parses it: one {@code key = value} entry per line, {@code #} comments, and values continued on the next
 * line by a trailing backslash. It keeps the raw lines too, for the checks of their syntax.
 *
 * @param name    the name of the file, for the messages of the assertions.
 * @param text    the whole text of the file.
 * @param lines   the raw lines of the file.
 * @param entries the entries of the file, in the order of the file (duplicates included).
 */
record MessagesFile(String name, String text, List<String> lines, List<Entry> entries) {

  /**
   * One entry of a message file.
   *
   * @param key   the key of the message.
   * @param value the value of the message, its continuation lines joined.
   * @param line  the number (1-based) of the line where the entry starts.
   */
  record Entry(String key, String value, int line) {
  }

  /** The start of an entry: a key, then {@code =}, then the value. */
  private static final Pattern ENTRY = Pattern.compile("^\\s*([^#\\s=][^=\\s]*)\\s*=\\s?(.*)$");

  /** The marker of a comment line. */
  private static final String COMMENT = "#";

  /** The backslash that continues a value on the next line. */
  private static final String CONTINUATION = "\\";

  /**
   * Reads a message file from the disk, decoding it strictly as UTF-8.
   *
   * @param path the path of the file.
   *
   * @return the {@link MessagesFile}.
   *
   * @throws IOException if the file cannot be read, or is not valid UTF-8
   *                     ({@link java.nio.charset.CharacterCodingException}).
   */
  static MessagesFile read(final Path path) throws IOException {
    final String text = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(Files.readAllBytes(path)))
        .toString();
    return parse(path.getFileName().toString(), text);
  }

  /**
   * Parses the text of a message file.
   *
   * @param name the name of the file.
   * @param text the text of the file.
   *
   * @return the {@link MessagesFile}.
   */
  static MessagesFile parse(final String name, final String text) {
    final List<String> lines = text.lines().toList();
    final List<Entry> entries = new ArrayList<>();
    int index = 0;
    while (index < lines.size()) {
      final String line = lines.get(index);
      final Matcher matcher = ENTRY.matcher(line);
      if (line.strip().startsWith(COMMENT) || !matcher.matches()) {
        index++;
        continue;
      }
      final int start = index + 1;
      final StringBuilder value = new StringBuilder(matcher.group(2));
      while (endsWithContinuation(value) && index + 1 < lines.size()) {
        value.setLength(value.length() - 1);
        index++;
        value.append(lines.get(index).strip());
      }
      entries.add(new Entry(matcher.group(1), value.toString().strip(), start));
      index++;
    }
    return new MessagesFile(name, text, lines, List.copyOf(entries));
  }

  /**
   * Tells whether a value goes on with the next line.
   *
   * @param value the value read so far.
   *
   * @return {@code true} if the value ends with a backslash.
   */
  private static boolean endsWithContinuation(final CharSequence value) {
    return value.toString().endsWith(CONTINUATION);
  }

  /**
   * Returns the keys of this file.
   *
   * @return the keys, without duplicates, in the order of the file.
   */
  List<String> keys() {
    return entries.stream().map(Entry::key).distinct().toList();
  }

}
