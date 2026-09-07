package protocol.json;

import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.Instant;

final class InstantTypeAdapter extends TypeAdapter<Instant> {
    @Override
    public void write(JsonWriter output, Instant value) throws IOException {
        output.value(value.toString());
    }

    @Override
    public Instant read(JsonReader input) throws IOException {
        String value = input.nextString();
        try {
            return Instant.parse(value);
        } catch (DateTimeException exception) {
            throw new JsonParseException("Invalid UTC timestamp", exception);
        }
    }
}
