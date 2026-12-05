package reivajh06.kata3;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;

import java.time.Instant;

public class JsonHandler {

	public static final Gson GSON = new GsonBuilder()
			.serializeNulls()
			.setPrettyPrinting()
			.registerTypeAdapter(Instant.class, (JsonSerializer<Instant>) (i, t, j) -> new JsonPrimitive(i.toString()))
			.create();

	public static String serialize(Object object) {
		return GSON.toJson(object);
	}

	public static <R> R deserialize(String json, Class<R> type) {
		return GSON.fromJson(json, type);
	}
}
