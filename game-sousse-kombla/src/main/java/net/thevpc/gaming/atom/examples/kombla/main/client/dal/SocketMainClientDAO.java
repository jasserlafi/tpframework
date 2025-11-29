package net.thevpc.gaming.atom.examples.kombla.main.client.dal;

import net.thevpc.gaming.atom.examples.kombla.main.shared.dal.ProtocolConstants;
import net.thevpc.gaming.atom.examples.kombla.main.shared.engine.AppConfig;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DefaultPlayer;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DefaultSprite;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DynamicGameModel;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.StartGameInfo;
import net.thevpc.gaming.atom.model.Player;
import net.thevpc.gaming.atom.model.Sprite;

import java.io.*;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Socket implementation of MainClientDAO
 */
public class SocketMainClientDAO implements MainClientDAO {

    private MainClientDAOListener listener;
    private Socket socket;
    private DataInputStream inputStream;
    private DataOutputStream outputStream;
    private AppConfig properties;
    private Thread receiveThread;
    private volatile boolean running;

    @Override
    public void start(MainClientDAOListener listener, AppConfig properties) {
        this.listener = listener;
        this.properties = properties;
        this.running = true;
    }

    @Override
    public StartGameInfo connect() {
        try {
            String serverAddress = properties.getServerAddress();
            int serverPort = properties.getServerPort();

            // Create socket connection
            socket = new Socket(serverAddress, serverPort);
            inputStream = new DataInputStream(socket.getInputStream());
            outputStream = new DataOutputStream(socket.getOutputStream());

            // Send player name (CONNECT command)
            String playerName = properties.getPlayerName();
            outputStream.writeUTF(playerName);
            outputStream.flush();

            // Read StartGameInfo from server
            StartGameInfo startGameInfo = readStartGameInfo();

            // Start thread to receive model updates
            onLoopRecieveModelChanged();

            return startGameInfo;

        } catch (IOException e) {
            throw new RuntimeException("Failed to connect to server", e);
        }
    }

    /**
     * Read StartGameInfo from socket
     */
    private StartGameInfo readStartGameInfo() throws IOException {
        int playerId = inputStream.readInt();
        int rows = inputStream.readInt();
        int cols = inputStream.readInt();

        int[][] maze = new int[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                maze[i][j] = inputStream.readInt();
            }
        }

        return new StartGameInfo(playerId, maze);
    }

    /**
     * Thread loop to receive model changes from server
     */
    private void onLoopRecieveModelChanged() {
        receiveThread = new Thread(() -> {
            try {
                while (running && !socket.isClosed()) {
                    // Read model updates from server
                    DynamicGameModel model = readModelUpdate();
                    if (model != null) {
                        listener.onModelChanged(model);
                    }
                }
            } catch (IOException e) {
                if (running) {
                    System.err.println("Connection lost: " + e.getMessage());
                }
            }
        });
        receiveThread.setDaemon(true);
        receiveThread.start();
    }

    /**
     * Read model update from socket
     */
    private DynamicGameModel readModelUpdate() throws IOException {
        // Read frame number
        long frame = inputStream.readLong();

        // Read players
        List<Player> players = readPlayers();

        // Read sprites
        List<Sprite> sprites = readSprites();

        return new DynamicGameModel(frame, sprites, players);
    }

    /**
     * Read player information from socket
     */
    private List<Player> readPlayers() throws IOException {
        int playerCount = inputStream.readInt();
        List<Player> players = new ArrayList<>();

        for (int i = 0; i < playerCount; i++) {
            int id = inputStream.readInt();
            String name = inputStream.readUTF();

            DefaultPlayer player = new DefaultPlayer();
            player.setId(id);
            player.setName(name);

            // Read properties (Map<String, Object>)
            int propCount = inputStream.readInt();
            for (int j = 0; j < propCount; j++) {
                String key = inputStream.readUTF();
                String value = inputStream.readUTF();
                player.setProperty(key, value);
            }

            players.add(player);
        }

        return players;
    }

    /**
     * Read sprite information from socket
     */
    private List<Sprite> readSprites() throws IOException {
        int spriteCount = inputStream.readInt();
        List<Sprite> sprites = new ArrayList<>();

        for (int i = 0; i < spriteCount; i++) {
            int id = inputStream.readInt();
            String kind = inputStream.readUTF();
            String name = inputStream.readUTF();
            double x = inputStream.readDouble();
            double y = inputStream.readDouble();
            double direction = inputStream.readDouble();
            int playerId = inputStream.readInt();

            DefaultSprite sprite = new DefaultSprite();
            sprite.setId(id);
            sprite.setKind(kind);
            sprite.setName(name);
            sprite.setLocation(x, y);
            sprite.setDirection(direction);
            sprite.setPlayerId(playerId);

            // Read properties (Map<String, Object>)
            int propCount = inputStream.readInt();
            for (int j = 0; j < propCount; j++) {
                String key = inputStream.readUTF();
                String value = inputStream.readUTF();
                sprite.setProperty(key, value);
            }

            sprites.add(sprite);
        }

        return sprites;
    }

    @Override
    public void sendMoveLeft() {
        try {
            outputStream.writeInt(ProtocolConstants.LEFT);
            outputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendMoveRight() {
        try {
            outputStream.writeInt(ProtocolConstants.RIGHT);
            outputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendMoveUp() {
        try {
            outputStream.writeInt(ProtocolConstants.UP);
            outputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendMoveDown() {
        try {
            outputStream.writeInt(ProtocolConstants.DOWN);
            outputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void sendFire() {
        try {
            outputStream.writeInt(ProtocolConstants.FIRE);
            outputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
