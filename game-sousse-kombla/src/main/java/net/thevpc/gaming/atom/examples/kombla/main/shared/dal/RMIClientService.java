package net.thevpc.gaming.atom.examples.kombla.main.shared.dal;

import net.thevpc.gaming.atom.examples.kombla.main.shared.model.DynamicGameModel;

import java.rmi.RemoteException;

public interface RMIClientService {

    void onModelChanged(DynamicGameModel model) throws RemoteException;


    void onGameOver(String message) throws RemoteException;

    void onMessage(String message) throws RemoteException;

    boolean ping() throws RemoteException;


}
