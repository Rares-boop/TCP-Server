import chat.GroupChat;
import chat.GroupMember;
import chat.Message;
import chat.User;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.PasswordAuthentication;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public class TcpServer {
    public static List<GroupChat> groupChats = Database.selectAllGroupChats();
    public static List<GroupMember> groupMembers = Database.selectAllGroupMembers();
    public static void main(String[] args){
        System.out.println("DA");
        new Thread(TcpServer::tcpServer).start();
    }

    public static void tcpServer(){
        try(ServerSocket serverSocket = new ServerSocket(15555)){
            while (true){
                Socket clientSocket = serverSocket.accept();
                ObjectOutputStream out =null;
                ObjectInputStream in = null;
                try{
                    out = new ObjectOutputStream(clientSocket.getOutputStream());
                    in = new ObjectInputStream(clientSocket.getInputStream());

                    String request = (String)in.readObject();

                    if(request.equalsIgnoreCase("GET_LOGIN")){
                        ObjectOutputStream finalOut = out;
                        ObjectInputStream finalIn = in;
                        new Thread(()->handleLogin(clientSocket, finalOut, finalIn)).start();
                    }
                    else if(request.equalsIgnoreCase("GET_REGISTER")){
                        ObjectOutputStream finalOut1 = out;
                        ObjectInputStream finalIn1 = in;
                        new Thread(()->handleRegister(clientSocket, finalOut1, finalIn1)).start();
                    }
                } catch (ClassNotFoundException e) {
                    throw new RuntimeException(e);
                }
            }
        } catch (IOException e) {
            System.out.println("CATCH TCP SERVER");
            throw new RuntimeException(e);
        }
    }

    /*public static void handleClient(ClientHandler handler){
         Socket socket = handler.socket;
         ObjectOutputStream out = handler.out;
         ObjectInputStream in = handler.in;
        try{

            System.out.println("Clint conectat ");

            while (true){
                byte[] msg = (byte[])in.readObject();
                System.out.println("Received from client " + handler.id + ": " +
                        HexFormat.of().formatHex(msg));

                synchronized (clients){
                    for(var c : clients){
                        if(c.user.getId()!=handler.id){
                            c.out.writeObject(msg);
                            c.out.flush();
                        }
                    }
                }
            }

        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or reset connection: " + handler.user.getUsername());
        }
        finally {
            try {
                in.close();
            } catch (Exception ignored) {}
            try {
                out.close();
            } catch (Exception ignored) {}
            try {
                socket.close();
            } catch (Exception ignored) {}

            synchronized (clients) {
                clients.remove(handler);
            }

            System.out.println("Cleaned up connection for user " + handler.user.getUsername());
        }
    }*/

    public static void handleClient(ClientHandler handler, GroupChat currentChat,
                                    List<GroupMember> currentMembers){

        System.out.println("--ENTERING HANDLE CLIENT--");
        currentMembers.stream().forEach(System.out::println);

        System.out.println("GROUP CHAT "+currentChat.toString());

        List<Message> chatMessages = Database.selectMessagesByGroup(currentChat.getId());

        System.out.println("GROUP MESSAGES ");
        chatMessages.stream().forEach(System.out::println);

        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;
        try{
            System.out.println("Clint conectat " + handler.id);

            //group member friend iese null a daca user 2 nu e conectat nu il vede merge
            GroupMember friend = currentMembers.stream().filter(member ->
                    Integer.compare(member.getUserId(), handler.id) != 0).findFirst().orElse(null);

            System.out.println("GROUP MEMBER FRIEND " + friend);

            int friendId;
            if (friend != null) {
                friendId = friend.getUserId();
            } else {
                friendId = 0;
            }

            System.out.println("FRIEND ID " + friendId);

            System.out.println("--WAITING FOR REQUEST--");
            Object request = in.readObject();
            System.out.println("REQUEST "+request);
            Object response;

            if (((String) request).equalsIgnoreCase("GET_MESSAGES")) {
                out.writeObject(chatMessages);
                out.flush();
            }

            //aici se sparge stram ul momentan
            System.out.println("--WAITING FOR RESPONSE--");
            /*response = in.readObject();
            System.out.println("RESPONSE "+response);
            if (((String) response).equalsIgnoreCase("OK")) {
                System.out.println("CLIENT RECEIVED MESSAGES " + handler.id);
            }*/

            while (true) {
                byte[] msg = (byte[]) in.readObject();
                System.out.println("Received from client " + handler.id + ": " +
                        HexFormat.of().formatHex(msg));

                /*Database.insertMessage(msg, System.currentTimeMillis(), handler.id,
                        currentChat.getId());*/

                synchronized (clients) {
                    for (var c : clients) {
                        if (c.user.getId() == friendId) {
                            System.out.println("SENDING TO CLIENT "+c.user.getId());

                            c.out.writeObject(msg);
                            c.out.flush();
                        }
                    }
                }
            }

        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or reset connection: " + handler.user.getUsername());
        }
    }

    public static void handleConversations(ClientHandler handler){
        List<GroupChat> currentUserGroupChats = Database.selectGroupChatsByUserId(handler.id);
        //ba trebuie sa fii foarte destept sa faci asa ceva
        List<GroupMember> currentUserGroupMembers = Database.selectGroupMembersByUserId(handler.id);

        System.out.println("ENTERING HANDLE CONVERSATIONS...");

        //test list sending
        /*byte[] aesKey = (new SecureRandom()).generateSeed(20);
        Database.insertGroupChat("user1, user2", aesKey);
        Database.insertGroupMember(1,1);
        Database.insertGroupMember(1,2);*/

        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;
        try{
            Object request;
            request = in.readObject();

            System.out.println("READING FROM CLIENT "+handler.id);

            if(request instanceof String && ((String) request).equalsIgnoreCase
                    ("GET_CONVERSATIONS")){
                out.writeObject(currentUserGroupChats);
                out.flush();

                System.out.println("SENDING LIST GROUP CHAT "+currentUserGroupChats.size());

                Object response;
                response = in.readObject();

                System.out.println("RESPONSE FROM USER "+response);

                out.writeObject(currentUserGroupMembers);
                out.flush();

                System.out.println("SENDING LIST GROUP MEMBERS "+currentUserGroupMembers.size());
            }

            //requesting a conversation

            System.out.println("ENTERING REQUEST CONVERSATION ");

            System.out.println("WAITING for GET_CONVERSATION from client " + handler.id);
            request = in.readObject();
            System.out.println("SERVER RECEIVED: " + request);
            if (((String) request).split(",")[0].equalsIgnoreCase("GET_CONVERSATION")) {
                int groupId = Integer.parseInt(((String) request).split(",")[1]);

                GroupChat currentGroupChat = currentUserGroupChats.stream().filter(groupChat ->
                            groupChat.getId() == groupId).findFirst().orElse(null);

                System.out.println("USER GROUP CHAT "+currentGroupChat.toString());

                if (currentGroupChat == null) {
                        out.writeObject("NOT_FOUND,404");
                        out.flush();

                        System.out.println("ENTER GROUP NOT FOUND ");
                    } else {
                        List<GroupMember> currentChatGroupMembers = Database.selectGroupMembersByChatId(groupId);

                        GroupMember userMember = currentChatGroupMembers.stream().filter(groupMember ->
                                groupMember.getUserId() == handler.id).findFirst().orElse(null);

                        System.out.println("ENTER GROUP FOUND ");

                        if (userMember == null) {
                            out.writeObject("GROUP_NOT_ALLOWED,201");
                            out.flush();

                            System.out.println("ENTER GROUP NOT ALLOWED ");
                        } else {
                            out.writeObject("OK,200");
                            out.flush();

                            System.out.println("ENTERING OK LOGIC ");

                            new Thread(() -> handleClient(handler, currentGroupChat, currentChatGroupMembers))
                                    .start();
                        }
                    }
            }
        } catch (IOException e) {
            //throw new RuntimeException(e);
            System.out.println("Client disconnected cleanly: " + handler.user.getUsername());
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    /*public static void handleConversations(ClientHandler handler){
        List<GroupChat> currentUserGroupChats = Database.selectGroupChatsByUserId(handler.id);
        List<GroupMember> currentUserGroupMembers = Database.selectGroupMembersByUserId(handler.id);

        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;

        try {
            // 1) Așteaptă GET_CONVERSATIONS
            Object request = in.readObject();
            if (request instanceof String && ((String) request).equalsIgnoreCase("GET_CONVERSATIONS")) {
                out.writeObject(currentUserGroupChats);
                out.flush();

                Object confirm = in.readObject(); // client trimite "OK" sau altceva
                // optional: validați confirm

                out.writeObject(currentUserGroupMembers);
                out.flush();
            } else {
                // request neașteptat -> ieși
                return;
            }

            // 2) Așteaptă GET_CONVERSATION (o singură dată)
            request = in.readObject();
            if (request instanceof String) {
                String[] parts = ((String) request).split(",");
                if (parts.length >= 2 && parts[0].equalsIgnoreCase("GET_CONVERSATION")) {
                    int groupId = Integer.parseInt(parts[1].trim());

                    GroupChat currentGroupChat = currentUserGroupChats.stream()
                            .filter(gc -> gc.getId() == groupId).findFirst().orElse(null);

                    if (currentGroupChat == null) {
                        out.writeObject("NOT_FOUND,404");
                        out.flush();
                        return;
                    }

                    List<GroupMember> currentGroupMembers = currentUserGroupMembers.stream()
                            .filter(gm -> gm.getGroupId() == groupId).toList();

                    boolean isMember = currentGroupMembers.stream()
                            .anyMatch(m -> m.getUserId() == handler.id);

                    if (!isMember) {
                        out.writeObject("GROUP_NOT_ALLOWED,201");
                        out.flush();
                        return;
                    }

                    // valid -> spune OK, pornește handlerul de chat și return din această metodă
                    out.writeObject("OK,200");
                    out.flush();

                    //new Thread(() -> handleClient(handler, currentGroupChat, currentGroupMembers)).start();
                    handleClient(handler, currentGroupChat, currentGroupMembers);
                    return;
                }
            }
        } catch (EOFException | java.net.SocketException se) {
            System.out.println("Client disconnected cleanly: " + handler.user.getUsername());
            se.printStackTrace(System.out);
            return;
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
            return;
        }
    }*/


    /*public static void handleConversations(ClientHandler handler) {
        Socket socket = handler.socket;
        ObjectOutputStream out = handler.out;
        ObjectInputStream in = handler.in;

        try {
            System.out.println("ENTERING HANDLE CONVERSATIONS FOR USER " + handler.id);

            while (true) { // loop ca să putem asculta multiple cereri
                Object request = in.readObject();
                System.out.println("Server received: " + request);

                if (request instanceof String && ((String) request).equalsIgnoreCase("GET_CONVERSATIONS")) {
                    // ia datele din baza de date
                    List<GroupChat> userGroupChats = Database.selectGroupChatsByUserId(handler.id);
                    List<GroupMember> userGroupMembers = Database.selectGroupMembersByUserId(handler.id);

                    // trimite mai întâi grupurile
                    out.writeObject(userGroupChats);
                    out.flush();

                    // așteaptă confirmarea de la client
                    Object response = in.readObject();
                    if (response instanceof String && ((String) response).equalsIgnoreCase("OK")) {
                        // trimite membri
                        out.writeObject(userGroupMembers);
                        out.flush();
                    }
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or stream error: " + handler.user.getUsername());
        }
    }*/

    public static void handleLogin(Socket socket, ObjectOutputStream out,
                                   ObjectInputStream in){
//        ObjectOutputStream out = null;
//        ObjectInputStream in = null;
        try{
//            out = new ObjectOutputStream(socket.getOutputStream());
//            out.flush();
//            in = new ObjectInputStream(socket.getInputStream());

            System.out.println("CLIENT TRYING TO CONNECT "+socket.getInetAddress());

            while (true) {
                String loginCredentials = (String) in.readObject();
                String usernameCheck = loginCredentials.split(",")[0];
                String password = loginCredentials.split(",")[1];
                String response = "Login credentials invalid";

                System.out.println("Username check "+usernameCheck);
                System.out.println("Password "+password);

                User user = Database.selectUserByUsername(usernameCheck);
                if(user!=null) {
                    System.out.println("User " + user.getUsername());
                    System.out.println("Passord hash " + user.getPasswordHash());
                    System.out.println("Extern password hash " + PasswordUtils.hashPassword(password, user.getSalt()));
                }

                if (user == null) {
                    out.writeObject(response);
                    out.flush();
                } else {
                    if (usernameCheck.equals(user.getUsername())) {
                        if (PasswordUtils.verifyPassword(password, user.getSalt(), user.getPasswordHash())) {
                            ClientHandler existing = clients.stream().filter(entry->entry.user.getUsername().equals(usernameCheck))
                                    .findFirst().orElse(null);

                            if(existing!=null){
                                response = "User already logged ";
                                out.writeObject(response);
                                out.flush();
                                return;
                            }

                            //trimitere informatii user
                            out.writeObject(user);
                            out.flush();

                            //adaugare in client handler
                            ClientHandler handler = new ClientHandler(user, out, in, socket, user.getId());
                            clients.add(handler);

                            List<GroupMember> currentUserGroupMembers = Database.selectGroupMembersByUserId(handler.id);
                            List<GroupChat> currentUserGroupChats = Database.selectGroupChatsByUserId(handler.id);

                            //test messages
                            byte[] test = "hello".getBytes(StandardCharsets.UTF_8);
                            GroupChat groupChat = new GroupChat(1,"Test", test);
                            //group member constrctor is (groupId, userId)
                            GroupMember member = new GroupMember(1,handler.id);
                            GroupMember memberFriend;
                            if(handler.id==1) {
                                memberFriend = new GroupMember(1, 2);
                            }
                            else{
                                memberFriend = new GroupMember(1, 1);
                            }
                            List<GroupMember> groupMembers = new ArrayList<>();
                            groupMembers.add(member);
                            groupMembers.add(memberFriend);

                            System.out.println("GROUP MEMEBERS HANDLE LOGIN TEST ");
                            groupMembers.stream().forEach(System.out::println);

                            //new Thread(() -> handleClient(handler, groupChat, groupMembers)).start();

                            new Thread(()->handleConversations(handler)).start();

                            break;

                        } else {
                            out.writeObject(response);
                            out.flush();
                        }
                    } else {
                        out.writeObject(response);
                        out.flush();
                    }
                }
            }

        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Client disconnected or reset connection: guest user");
        }
    }

    public static void handleRegister(Socket socket, ObjectOutputStream out,
                                      ObjectInputStream in){
        try{
            System.out.println("CLIENT TRYING TO REGISTER "+socket.getInetAddress());

            while (true) {
                String response = "Username is already in use";
                String newCredentials = (String) in.readObject();

                String newUser = newCredentials.split(",")[0];
                String newPassword = newCredentials.split(",")[1];

                //check username
                User userData = Database.selectUserByUsername(newUser);

                if (userData != null) {
                    out.writeObject(response);
                    out.flush();

                    return;
                }
                else{
                    String newSalt = PasswordUtils.generateSalt(50);
                    String newHashedPassword = PasswordUtils.hashPassword(newPassword, newSalt);
                    Database.insertUser(newUser, newHashedPassword, newSalt, System.currentTimeMillis());

                    userData = Database.selectUserByUsername(newUser);

                    out.writeObject(userData);
                    out.flush();

                    ClientHandler handler = new ClientHandler(userData, out, in, socket, userData.getId());
                    clients.add(handler);
                    List<GroupMember> currentUserGroupMembers = Database.selectGroupMembersByUserId(handler.id);
                    List<GroupChat> currentUserGroupChats = Database.selectGroupChatsByUserId(handler.id);

                    //test messages
                    byte[] test = "hello".getBytes(StandardCharsets.UTF_8);
                    GroupChat groupChat = new GroupChat(1,"Test", test);
                    //group member constrctor is (groupId, userId)
                    GroupMember member = new GroupMember(1,handler.id);
                    GroupMember memberFriend;
                    if(handler.id==1) {
                        memberFriend = new GroupMember(1, 2);
                    }
                    else{
                        memberFriend = new GroupMember(1, 1);
                    }
                    List<GroupMember> groupMembers = new ArrayList<>();
                    groupMembers.add(member);
                    groupMembers.add(memberFriend);

                    System.out.println("GROUP MEMEBERS HANDLE REGISTER TEST ");
                    groupMembers.stream().forEach(System.out::println);

                    //new Thread(() -> handleClient(handler, groupChat, groupMembers)).start();

                    new Thread(()->handleConversations(handler)).start();

                    break;
                }
            }

        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    static class ClientHandler{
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
    static final List<ClientHandler> clients = new ArrayList<>();
}
