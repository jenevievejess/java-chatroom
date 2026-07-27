package org.example;

import java.io.*;
import java.net.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Server {
    // List of all active client handlers
    static Vector<ClientHandler> ar = new Vector<>();

    // Generate sequential 5-digit IDs
    static int idCounter = 0;

    // File to save all chat messages and system notifications
    static final String HISTORY_FILE = "chat_history.txt";

    // Lock object to synchronize file writes (prevent corruption when multiple threads write)
    static final Object fileLock = new Object();

    // Broadcast messages
    public static void broadcast(String msg, ClientHandler exclude) {
        synchronized (ar) {
            for (ClientHandler c : ar) {
                if (c.isLoggedIn && c != exclude) {
                    try {
                        c.dos.writeUTF(msg);
                    } catch (IOException e) {
                        System.out.println("Failed to send to " + c.id + ":" + c.username + " - they may have disconnected");
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        ServerSocket ss = new ServerSocket(6666);
        System.out.println("Server started on port 6666");

        // Infinite loop to accept new clients
        while (true) {
            Socket s = ss.accept();  // blocks until a client connects
            System.out.println("New client connected: " + s);

            DataInputStream dis = new DataInputStream(s.getInputStream());
            DataOutputStream dos = new DataOutputStream(s.getOutputStream());

            // First message from client is the chosen username
            String username = dis.readUTF();
            // Generate a 5-digit ID
            String id = String.format("%05d", idCounter++);

            // Create a new handler for this client
            ClientHandler client = new ClientHandler(s, id, username, dis, dos);

            // Add to active list
            synchronized (ar) {
                ar.add(client);
            }

            // Start the client's thread to handle their messages
            Thread t = new Thread(client);
            t.start();

            // Welcome information to the new client

            // 1. Its own ID
            dos.writeUTF("Your ID is " + id);

            // 2. List of current users (excluding itself)
            StringBuilder userList = new StringBuilder("--- Current users: ");
            synchronized (ar) {
                for (ClientHandler c : ar) {
                    if (c != client && c.isLoggedIn) {
                        userList.append("[").append(c.id).append(":").append(c.username).append("] ");
                    }
                }
            }
            userList.append("---");
            dos.writeUTF(userList.toString());

            // 3. Chat history from file (synchronized to avoid concurrent reading issues)
            synchronized (fileLock) {
                try (BufferedReader br = new BufferedReader(new FileReader(HISTORY_FILE))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        dos.writeUTF(line);
                    }
                } catch (FileNotFoundException e) {
                    // No history yet
                }
            }

            // Broadcast join message to everyone else (excluding the new client)
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            String joinMsg = "[" + time + "] [" + id + ":" + username + "] has joined the chat.";
            broadcast(joinMsg, client);  // exclude the new client

            // Save join message to history file
            synchronized (fileLock) {
                try (FileWriter fw = new FileWriter(HISTORY_FILE, true);
                     BufferedWriter bw = new BufferedWriter(fw);
                     PrintWriter out = new PrintWriter(bw)) {
                    out.println(joinMsg);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}


class ClientHandler implements Runnable {
    final String id;               // 5-digit ID
    final String username;          // Username
    final DataInputStream dis;
    final DataOutputStream dos;
    final Socket s;
    volatile boolean isLoggedIn;

    public ClientHandler(Socket s, String id, String username,
                         DataInputStream dis, DataOutputStream dos) {
        this.s = s;
        this.id = id;
        this.username = username;
        this.dis = dis;
        this.dos = dos;
        this.isLoggedIn = true;
    }

    @Override
    public void run() {
        String received;
        try {
            // Main loop: read messages from this client
            while (isLoggedIn) {
                try {
                    received = dis.readUTF();

                    // If client explicitly wants to logout
                    if (received.equals("logout")) {
                        break;
                    }

                    // Create a formatted message with timestamp, ID, and username
                    String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
                    String formattedMsg = "[" + time + "] [" + id + ":" + username + "] " + received;

                    synchronized (Server.fileLock) {
                        try (FileWriter fw = new FileWriter(Server.HISTORY_FILE, true);
                             BufferedWriter bw = new BufferedWriter(fw);
                             PrintWriter out = new PrintWriter(bw)) {
                            out.println(formattedMsg);
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }

                    // Broadcast to all clients (including the sender)
                    Server.broadcast(formattedMsg, null);

                } catch (EOFException e) {
                    // Client closed connection abruptly (like closed terminal)
                    System.out.println("Client " + id + ":" + username + " disconnected abruptly (closed terminal)");
                    break;
                } catch (IOException e) {
                    // Other I/O errors treat as disconnection
                    System.out.println("Connection error for client " + id + ":" + username + ": " + e.getMessage());
                    break;
                }
            }
        } finally {
            cleanup();
        }
    }

    // Cleanup
    private void cleanup() {
        isLoggedIn = false;

        // Remove from active list
        synchronized (Server.ar) {
            Server.ar.remove(this);
        }

        // Close resources
        try {
            if (dis != null) dis.close();
            if (dos != null) dos.close();
            if (s != null && !s.isClosed()) s.close();
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Leave message
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String leaveMsg = "[" + time + "] [" + id + ":" + username + "] has left the chat.";

        // Broadcast to other clients
        Server.broadcast(leaveMsg, this);

        // Save leave message
        synchronized (Server.fileLock) {
            try (FileWriter fw = new FileWriter(Server.HISTORY_FILE, true);
                 BufferedWriter bw = new BufferedWriter(fw);
                 PrintWriter out = new PrintWriter(bw)) {
                out.println(leaveMsg);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        System.out.println("Client " + id + ":" + username + " cleaned up and removed");
    }
}