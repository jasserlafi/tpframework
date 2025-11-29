package net.thevpc.gaming.atom.examples.kombla.main.server.dal;

import net.thevpc.gaming.atom.examples.kombla.main.shared.dal.ProtocolConstants;
import net.thevpc.gaming.atom.examples.kombla.main.shared.engine.AppConfig;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DynamicGameModel;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.StartGameInfo;
import net.thevpc.gaming.atom.model.Player;
import net.thevpc.gaming.atom.model.Sprite;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SocketMainServerDAO implements MainServerDAO {

    private MainServerDAOListener listener;
    private ServerSocket serverSocket;
    AppConfig properties;
    private ExecutorService executorService;
    private volatile boolean running;

    // Map pour gérer les sessions clients
    private Map<Integer, ClientSession> playerToSocketMap = new HashMap<>();

    @Override
    public void start(MainServerDAOListener listener, AppConfig properties) {
        this.listener = listener;
        this.executorService = Executors.newCachedThreadPool();
        this.properties = properties;
        this.running = true;

        int port = properties.getServerPort();

        // Démarrer le serveur dans un nouveau thread
        Thread serverThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                System.out.println("Serveur démarré sur le port " + port);

                while (running) {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("Nouveau client connecté");

                    // Créer une session client et la traiter
                    ClientSession session = new ClientSession(-1, clientSocket);
                    executorService.submit(() -> processClient(session));
                }
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        });

        serverThread.start();
    }

    private void processClient(ClientSession session) {
        try (DataInputStream in = new DataInputStream(session.getSocket().getInputStream());
                DataOutputStream out = new DataOutputStream(session.getSocket().getOutputStream())) {

            session.setInputStream(in);
            session.setOutputStream(out);

            // Handle CONNECT command
            handleConnect(session, in, out);

            // Process commands from client
            while (running && !session.getSocket().isClosed()) {
                int command = in.readInt();

                switch (command) {
                    case ProtocolConstants.LEFT:
                        listener.onReceiveMoveLeft(session.getPlayerId());
                        break;
                    case ProtocolConstants.RIGHT:
                        listener.onReceiveMoveRight(session.getPlayerId());
                        break;
                    case ProtocolConstants.UP:
                        listener.onReceiveMoveUp(session.getPlayerId());
                        break;
                    case ProtocolConstants.DOWN:
                        listener.onReceiveMoveDown(session.getPlayerId());
                        break;
                    case ProtocolConstants.FIRE:
                        listener.onReceiveReleaseBomb(session.getPlayerId());
                        break;
                    default:
                        System.err.println("Unknown command: " + command);
                        break;
                }
            }

        } catch (IOException e) {
            System.out.println("Client disconnected: " + e.getMessage());
        } finally {
            // Clean up session
            if (session.getPlayerId() != -1) {
                playerToSocketMap.remove(session.getPlayerId());
            }
            try {
                session.getSocket().close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }

    private void handleConnect(ClientSession session, DataInputStream in, DataOutputStream out) throws IOException {
        String playerName = in.readUTF();

        // Notifier le métier et récupérer les infos de démarrage
        StartGameInfo startInfo = listener.onReceivePlayerJoined(playerName);

        // Stocker la session avec l'ID du joueur
        session.setPlayerId(startInfo.getPlayerId());
        playerToSocketMap.put(startInfo.getPlayerId(), session);

        // Envoyer les informations de démarrage
        Envoyer(out, startInfo);
    }

    private void Envoyer(DataOutputStream out, StartGameInfo startInfo) throws IOException {
        out.writeInt(startInfo.getPlayerId());
        out.writeInt(startInfo.getMaze().length);
        out.writeInt(startInfo.getMaze()[0].length);

        for (int i = 0; i < startInfo.getMaze().length; i++) {
            for (int j = 0; j < startInfo.getMaze()[i].length; j++) {
                out.writeInt(startInfo.getMaze()[i][j]);
            }
        }
        out.flush();
    }

    @Override
    public void sendModelChanged(DynamicGameModel model) {
        for (ClientSession session : playerToSocketMap.values()) {
            if (!session.getSocket().isClosed()) {
                try {
                    DataOutputStream out = session.getOutputStream();

                    // Write frame
                    out.writeLong(model.getFrame());

                    // Write players
                    writePlayers(out, model.getPlayers());

                    // Write sprites
                    writeSprites(out, model.getSprites());

                    out.flush();
                } catch (IOException e) {
                    System.err.println("Error sending model to client: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Write players to output stream
     */
    private void writePlayers(DataOutputStream out, List<Player> players) throws IOException {
        out.writeInt(players.size());

        for (Player player : players) {
            out.writeInt(player.getId());
            out.writeUTF(player.getName());

            // Write properties
            Map<String, Object> props = player.getProperties();
            if (props == null) {
                out.writeInt(0);
            } else {
                out.writeInt(props.size());
                for (Map.Entry<String, Object> entry : props.entrySet()) {
                    out.writeUTF(entry.getKey());
                    out.writeUTF(entry.getValue() != null ? entry.getValue().toString() : "");
                }
            }
        }
    }

    /**
     * Write sprites to output stream
     */
    private void writeSprites(DataOutputStream out, List<Sprite> sprites) throws IOException {
        out.writeInt(sprites.size());

        for (Sprite sprite : sprites) {
            out.writeInt(sprite.getId());
            out.writeUTF(sprite.getKind());
            out.writeUTF(sprite.getName());
            out.writeDouble(sprite.getX());
            out.writeDouble(sprite.getY());
            out.writeDouble(sprite.getDirection());
            out.writeInt(sprite.getPlayerId());

            // Write properties
            Map<String, Object> props = sprite.getProperties();
            if (props == null) {
                out.writeInt(0);
            } else {
                out.writeInt(props.size());
                for (Map.Entry<String, Object> entry : props.entrySet()) {
                    out.writeUTF(entry.getKey());
                    out.writeUTF(entry.getValue() != null ? entry.getValue().toString() : "");
                }
            }
        }
    }

    // Classe interne ClientSession
    private static class ClientSession {
        private int playerId;
        private Socket socket;
        private DataInputStream inputStream;
        private DataOutputStream outputStream;

        public ClientSession(int playerId, Socket socket) {
            this.playerId = playerId;
            this.socket = socket;
        }

        // Getters et Setters
        public int getPlayerId() {
            return playerId;
        }

        public void setPlayerId(int playerId) {
            this.playerId = playerId;
        }

        public Socket getSocket() {
            return socket;
        }

        public DataInputStream getInputStream() {
            return inputStream;
        }

        public void setInputStream(DataInputStream inputStream) {
            this.inputStream = inputStream;
        }

        public DataOutputStream getOutputStream() {
            return outputStream;
        }

        public void setOutputStream(DataOutputStream outputStream) {
            this.outputStream = outputStream;
        }
    }
}