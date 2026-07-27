package org.example;

import java.io.*;
import java.net.*;
import java.util.Scanner;

public class Client {
    // Server port: must match the server's port
    final static int ServerPort = 6666;

    public static void main(String args[]) throws UnknownHostException, IOException {
        Scanner scn = new Scanner(System.in);

        // Connect to the server on localhost
        InetAddress ip = InetAddress.getByName("localhost");
        Socket s = new Socket(ip, ServerPort);

        DataInputStream dis = new DataInputStream(s.getInputStream());
        DataOutputStream dos = new DataOutputStream(s.getOutputStream());

        // Ask user for a username and send it to the server
        System.out.print("Enter your username: ");
        String username = scn.nextLine();
        dos.writeUTF(username);

        // Thread to send messages (reads from keyboard)
        Thread sendMessage = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    String msg = scn.nextLine();
                    try {
                        dos.writeUTF(msg);
                        if (msg.equals("logout")) {
                            // If user types logout, close socket and exit thread
                            s.close();
                            break;
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                        break;
                    }
                }
            }
        });

        // Thread to receive messages (reads from server)
        Thread readMessage = new Thread(new Runnable() {
            @Override
            public void run() {
                while (true) {
                    try {
                        // Read and print any message from the server
                        String msg = dis.readUTF();
                        System.out.println(msg);
                    } catch (IOException e) {
                        // Socket closed or error: exit thread
                        break;
                    }
                }
            }
        });

        // Start both threads
        sendMessage.start();
        readMessage.start();
    }
}