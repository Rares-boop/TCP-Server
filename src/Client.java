import chat.User;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.Scanner;

import static java.lang.Thread.sleep;

public class Client {
    public static void main(String[] args){
        System.out.println("DA");
        new Thread(Client::tcpClient).start();
    }

    public static void tcpClient(){
        Socket socket = null;
        ObjectOutputStream out = null;
        ObjectInputStream in = null;
        try{
            socket = new Socket("localhost", 5555);
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

            Scanner scanner = new Scanner(System.in);
            String username, password;
            boolean ok = false;

            while (!ok) {
                System.out.println("Introduceti username ");
                username = scanner.nextLine();

                System.out.println("Introduceti parola ");
                password = scanner.nextLine();

                out.writeObject(username + "," + password);
                out.flush();

                Object response = in.readObject();
                User userContext = null;
                if (response instanceof User) {
                    userContext = (User) response;

                    System.out.println("Login successful ");
                    System.out.println("You are " + userContext);
                    ok = true;
                } else {
                    System.out.println((String) response);
                }
            }

            /*while (true){
                sleep(1000);
            }*/

            System.out.println("Message portion ");

            final ObjectInputStream finalIn = in;
            final ObjectOutputStream finalOut = out;

            new Thread(()->{
                try {
                    while (true) {
                        byte[] msg = (byte[]) finalIn.readObject();
                        String text = new String(msg);
                        System.out.println("Friend "+ text);
                    }
                } catch (IOException | ClassNotFoundException e) {
                    throw new RuntimeException(e);
                }
            }).start();

            while (true){
                System.out.println("You ");
                String msg = scanner.nextLine();

                out.writeObject(msg.getBytes());
                out.flush();
            }

        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        } finally {
            try{
                if(in!=null){
                    in.close();
                }
                if(out != null){
                    out.close();
                }
                if(socket!=null){
                    socket.close();
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
