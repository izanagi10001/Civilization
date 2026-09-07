package client.controller;

import client.network.SendReceipt;

@FunctionalInterface
public interface ChatUiActions {
    SendReceipt sendChat(String text);
}
