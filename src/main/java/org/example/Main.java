package org.example;

import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        int port = Integer.getInteger("server.port", 8080);
        ApiServer apiServer = new ApiServer(port);
        apiServer.start();

        System.out.println("API em execucao: http://localhost:" + apiServer.getPort());
        System.out.println("Pressione Ctrl+C para encerrar.");
    }
}
