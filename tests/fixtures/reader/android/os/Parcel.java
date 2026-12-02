package android.os;
/** JVM-only Binder transport fixture, never packaged in the app. */
public class Parcel {
    public static int obtained, recycled;
    public String token, writtenString;
    public IBinder writtenBinder;
    public int result, available = 4, writtenInt;
    public RuntimeException exception;
    public static Parcel obtain() { obtained++; return new Parcel(); }
    public void writeStrongBinder(IBinder value) { writtenBinder = value; }
    public void writeString(String value) { writtenString = value; }
    public void writeInterfaceToken(String value) { token = value; }
    public void writeStrongBinder(IBinder value) { writtenBinder = value; }
    public void writeString(String value) { writtenString = value; }
    public void writeInt(int value) { writtenInt = value; }
    public void readException() { if (exception != null) throw exception; }
    public int dataAvail() { return available; }
    public int readInt() { return result; }
    public void recycle() { recycled++; }
}
