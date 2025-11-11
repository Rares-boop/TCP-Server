import chat.GroupChat;
import chat.GroupMember;
import chat.Message;
import chat.User;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.security.SecureRandom;

public class Test {
    public static List<GroupChat> groupChats = Database.selectAllGroupChats();
    public static List<GroupMember> groupMembers = Database.selectAllGroupMembers();
    static final List<ClientHandler> clients = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("SERVER STARTED");
        new Thread(Test::tcpServer).start();
    }

    public static void tcpServer() {
        try (ServerSocket serverSocket = new ServerSocket(15555)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New connection from " + clientSocket.getInetAddress());

                ObjectOutputStream out = new ObjectOutputStream(clientSocket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream());

                String request = (String) in.readObject();
                if (request.equalsIgnoreCase("GET_LOGIN")) {
                    new Thread(() -> handleLogin(clientSocket, out, in)).start();
                } else if (request.equalsIgnoreCase("GET_REGISTER")) {
                    new Thread(() -> handleRegister(clientSocket, out, in)).start();
                }
            }
        } catch (Exception e) {
            System.out.println("CATCH TCP SERVER");
            e.printStackTrace();
        }
    }

    // ✅ Login handler
    public static void handleLogin(Socket socket, ObjectOutputStream out, ObjectInputStream in) {
        try {
            System.out.println("CLIENT TRYING TO CONNECT " + socket.getInetAddress());

            while (true) {
                String loginCredentials = (String) in.readObject();
                String usernameCheck = loginCredentials.split(",")[0];
                String password = loginCredentials.split(",")[1];
                String response = "Login credentials invalid";

                User user = Database.selectUserByUsername(usernameCheck);
                if (user == null) {
                    out.writeObject(response);
                    out.flush();
                    continue;
                }

                if (PasswordUtils.verifyPassword(password, user.getSalt(), user.getPasswordHash())) {
                    ClientHandler existing = clients.stream()
                            .filter(entry -> entry.user.getUsername().equals(usernameCheck))
                            .findFirst().orElse(null);

                    if (existing != null) {
                        out.writeObject("User already logged");
                        out.flush();
                        return;
                    }

                    out.writeObject(user);
                    out.flush();

                    ClientHandler handler = new ClientHandler(user, out, in, socket, user.getId());
                    clients.add(handler);

                    System.out.println("LOGIN SUCCESS: " + user.getUsername());

                    new Thread(() -> handleConversations(handler)).start();
                    break;
                } else {
                    out.writeObject(response);
                    out.flush();
                }
            }

        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or reset connection (login)");
        }
    }

    // ✅ Register handler
    public static void handleRegister(Socket socket, ObjectOutputStream out, ObjectInputStream in) {
        try {
            System.out.println("CLIENT TRYING TO REGISTER " + socket.getInetAddress());

            while (true) {
                String newCredentials = (String) in.readObject();
                String newUser = newCredentials.split(",")[0];
                String newPassword = newCredentials.split(",")[1];

                User existing = Database.selectUserByUsername(newUser);
                if (existing != null) {
                    out.writeObject("Username is already in use");
                    out.flush();
                    return;
                }

                String salt = PasswordUtils.generateSalt(50);
                String hash = PasswordUtils.hashPassword(newPassword, salt);
                Database.insertUser(newUser, hash, salt, System.currentTimeMillis());

                User userData = Database.selectUserByUsername(newUser);
                out.writeObject(userData);
                out.flush();

                ClientHandler handler = new ClientHandler(userData, out, in, socket, userData.getId());
                clients.add(handler);

                System.out.println("REGISTER SUCCESS: " + newUser);

                new Thread(() -> handleConversations(handler)).start();
                break;
            }

        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or reset connection (register)");
        }
    }

    // ✅ Handle user conversations list + request to open one
    public static void handleConversations(ClientHandler handler) {
        List<GroupChat> currentUserGroupChats = Database.selectGroupChatsByUserId(handler.id);
        List<GroupMember> currentUserGroupMembers = Database.selectGroupMembersByUserId(handler.id);

        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;

        try {
            System.out.println("ENTERING HANDLE CONVERSATIONS...");

            Object request = in.readObject();
            if ("GET_CONVERSATIONS".equalsIgnoreCase((String) request)) {
                out.writeObject(currentUserGroupChats);
                out.flush();

                System.out.println("SENT GROUP CHATS " + currentUserGroupChats.size());

                Object response = in.readObject();
                System.out.println("RESPONSE FROM USER: " + response);

                out.writeObject(currentUserGroupMembers);
                out.flush();

                System.out.println("SENT GROUP MEMBERS " + currentUserGroupMembers.size());
            }

            request = in.readObject();
            if (((String) request).startsWith("GET_CONVERSATION")) {
                int groupId = Integer.parseInt(((String) request).split(",")[1]);
                GroupChat currentGroupChat = currentUserGroupChats.stream()
                        .filter(g -> g.getId() == groupId)
                        .findFirst().orElse(null);

                if (currentGroupChat == null) {
                    out.writeObject("NOT_FOUND,404");
                    out.flush();
                    return;
                }

                List<GroupMember> currentGroupMembers = currentUserGroupMembers.stream()
                        .filter(gm -> gm.getGroupId() == groupId)
                        .toList();

                boolean isMember = currentGroupMembers.stream()
                        .anyMatch(m -> m.getUserId() == handler.id);

                if (!isMember) {
                    out.writeObject("GROUP_NOT_ALLOWED,201");
                    out.flush();
                    return;
                }

                out.writeObject("OK,200");
                out.flush();

                System.out.println("Starting message thread for user " + handler.id);
                new Thread(() -> handleClient(handler, currentGroupChat, currentGroupMembers)).start();
            }

        } catch (Exception e) {
            System.out.println("Client disconnected cleanly: " + handler.user.getUsername());
        }
    }

    // ✅ Handle chat messages within one conversation (no new port)
    public static void handleClient(ClientHandler handler, GroupChat currentChat,
                                    List<GroupMember> currentMembers) {
        System.out.println("ENTERING HANDLE CLIENT for chat " + currentChat.getName());

        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;

        List<Message> chatMessages = Database.selectMessagesByGroup(currentChat.getId());

        try {
            GroupMember friend = currentMembers.stream()
                    .filter(member -> member.getUserId() != handler.id)
                    .findFirst()
                    .orElse(null);

            int friendId = (friend != null) ? friend.getUserId() : 0;
            System.out.println("FRIEND ID " + friendId);

            Object req = in.readObject();
            if ("GET_MESSAGES".equalsIgnoreCase((String) req)) {
                out.writeObject(chatMessages);
                out.flush();
            }

            Object resp = in.readObject();
            if ("OK".equalsIgnoreCase((String) resp)) {
                System.out.println("CLIENT RECEIVED MESSAGES " + handler.id);
            }

            while (true) {
                byte[] msg = (byte[]) in.readObject();
                System.out.println("Received from " + handler.id + ": " + HexFormat.of().formatHex(msg));

                // Save in DB if needed
                // Database.insertMessage(msg, System.currentTimeMillis(), handler.id, currentChat.getId());

                synchronized (clients) {
                    for (var c : clients) {
                        if (c.user.getId() == friendId) {
                            c.out.writeObject(msg);
                            c.out.flush();
                        }
                    }
                }
            }

        } catch (Exception e) {
            System.out.println("Client disconnected or error: " + handler.user.getUsername());
        } finally {
            synchronized (clients) {
                clients.remove(handler);
            }
            System.out.println("Cleaned up connection for user " + handler.user.getUsername());
        }
    }

    // ✅ Inner handler class
    static class ClientHandler {
        User user;
        ObjectOutputStream out;
        ObjectInputStream in;
        Socket socket;
        int id;

        public ClientHandler(User user, ObjectOutputStream out, ObjectInputStream in, Socket socket, int id) {
            this.user = user;
            this.out = out;
            this.in = in;
            this.socket = socket;
            this.id = id;
        }
    }
}
