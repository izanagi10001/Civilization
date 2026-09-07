package protocol.json;

import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import protocol.message.MessageId;

import java.io.IOException;

final class MessageIdTypeAdapter extends TypeAdapter<MessageId> {
    @Override
    public void write(JsonWriter output, MessageId value) throws IOException {
        output.value(value.toString());
    }

    @Override
    public MessageId read(JsonReader input) throws IOException {
        String value = input.nextString();
        try {
            return MessageId.parse(value);
        } catch (IllegalArgumentException exception) {
            throw new JsonParseException("Invalid message identifier", exception);
        }
    }
}
