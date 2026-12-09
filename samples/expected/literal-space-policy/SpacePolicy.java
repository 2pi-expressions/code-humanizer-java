import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.function.IntSupplier;

class SpacePolicy< Value extends Comparable< Value > > {
    @Target( ElementType.TYPE_USE )
    @interface Unit {String value();}

    static IntSupplier action( int[] data ) {
        return ( ) -> {return data[ 0 ];};
    }

    int[] row = new int[] {1, 2};
    int initial = ( ( int )row[ 0 ] );
    String first( @Unit( "slot" ) String... indexes ) {return indexes[ 0 ];}
    int day( int ordinal ) {return ordinal;} // gap after marker
    int square( int argument ) {return argument * argument;} // both comment gaps
}
