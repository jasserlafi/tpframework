package net.thevpc.gaming.atom.examples.kombla.main.shared.dal;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DefaultPlayer;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DynamicGameModel;
import net.thevpc.gaming.atom.examples.kombla.main.shared.model.StartGameInfo;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface RMIServerService<ServerStats> {

    StartGameInfo connect(String playerName, RMIClientService clientCallback) throws RemoteException;


    void disconnect(int playerId) throws RemoteException;
    void moveLeft(int playerId) throws RemoteException;
    void moveRight(int playerId) throws RemoteException;
    void moveUp(int playerId) throws RemoteException;
    void moveDown(int playerId) throws RemoteException;

    void dropBomb(int playerId) throws RemoteException;


    DynamicGameModel getCurrentModel() throws RemoteException;

    java.util.List<DefaultPlayer> getConnectedPlayers() throws RemoteException;

    boolean ping() throws RemoteException;

    ServerStats getServerStats() throws RemoteException;
}
