package it.driveradio.fm;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
public final class RootCheckRunnerTest {
    static class FakeProcess extends Process {
        final InputStream out, err;
        final ByteArrayOutputStream input = new ByteArrayOutputStream();
        final int code; final boolean pending;
        boolean destroyed;
        FakeProcess(String out, String err, int code, boolean pending) {
            this.out=new ByteArrayInputStream(out.getBytes(StandardCharsets.UTF_8));
            this.err=new ByteArrayInputStream(err.getBytes(StandardCharsets.UTF_8));this.code=code;this.pending=pending;
        }
        public OutputStream getOutputStream(){return input;}
        public InputStream getInputStream(){return out;}
        public InputStream getErrorStream(){return err;}
        public int waitFor(){return code;}
        public int exitValue(){if(pending)throw new IllegalThreadStateException();return code;}
        public void destroy(){destroyed=true;}
    }
    public static void main(String[] args) {
        require(RootCheckRunner.confirmsRoot(0,"uid=0(root) gid=0(root) groups=0(root)\n"));
        require(RootCheckRunner.confirmsRoot(0,"uid=0 gid=0\n"));
        require(!RootCheckRunner.confirmsRoot(1,"uid=0(root) gid=0(root)\n"));
        require(!RootCheckRunner.confirmsRoot(0,"uid=1000(system) gid=1000(system)\n"));
        require(!RootCheckRunner.confirmsRoot(0,"error: uid=0\n"));
        require(!RootCheckRunner.confirmsRoot(0,"euid=0\n"));
        FakeProcess root=new FakeProcess("uid=0(root) gid=0(root)\n","",0,false);
        require(RootCheckRunner.await(root,new AtomicBoolean(),100).status==RootCheckRunner.Status.GRANTED);
        require(root.destroyed && root.input.size()==0);
        FakeProcess misleading=new FakeProcess("uid=10132(u0_a132) gid=10132\n","uid=0(root)\n",0,false);
        require(RootCheckRunner.await(misleading,new AtomicBoolean(),100).status==RootCheckRunner.Status.NOT_CONFIRMED);
        FakeProcess hanging=new FakeProcess("uid=0(root)\n","",0,true);
        require(RootCheckRunner.await(hanging,new AtomicBoolean(),1).status==RootCheckRunner.Status.TIMEOUT);
        require(hanging.destroyed);
        FakeProcess canceled=new FakeProcess("uid=0(root)\n","",0,false);
        require(RootCheckRunner.await(canceled,new AtomicBoolean(true),100).status==RootCheckRunner.Status.CANCELED);
        require(canceled.destroyed);
        FakeProcess flooding=new FakeProcess(new String(new char[10000]).replace('\0','x'),"",0,false);
        require(RootCheckRunner.await(flooding,new AtomicBoolean(),100).output.length()==2048);
        System.out.println("Root check verified with simulated processes: UID/exit validation, stderr rejection, timeout/cancel cleanup and bounded output. No host su executed.");
    }
    static void require(boolean valid){if(!valid)throw new AssertionError();}
}
