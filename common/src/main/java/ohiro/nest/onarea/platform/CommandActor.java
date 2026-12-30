package ohiro.nest.onarea.platform;

public interface CommandActor {
    void sendMessage(String message);
    boolean hasPermission(String permission);
}
