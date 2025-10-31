import chat.User;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public class TcpServer {
    public static void main(String[] args){
        System.out.println("DA");
        new Thread(TcpServer::tcpServer).start();
    }

    public static void tcpServer(){
        try(ServerSocket serverSocket = new ServerSocket(15555)){
            while (true){
                Socket clientSocket = serverSocket.accept();
                new Thread(()->handleLogin(clientSocket)).start();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void handleClient(ClientHandler handler){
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

        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    public static void handleLogin(Socket socket){
        ObjectOutputStream out = null;
        ObjectInputStream in = null;
        try{
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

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
                            //trimitere informatii user
                            out.writeObject(user);
                            out.flush();

                            //adaugare in client handler
                            ClientHandler handler = new ClientHandler(user, out, in, socket, user.getId());
                            clients.add(handler);
                            new Thread(() -> handleClient(handler)).start();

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
