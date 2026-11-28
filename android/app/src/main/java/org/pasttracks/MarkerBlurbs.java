package org.pasttracks;
import java.util.*;

/** Editorial summaries checked against the supplied workbook's MarkerText, keyed by Atlas ID. */
final class MarkerBlurbs {
    private static final Map<String,String> TEXT=new HashMap<>();
    static {
        TEXT.put("5201011675","This congregation began in 1898 with twelve charter members. Its early meetings shared Katy's schoolhouse with other denominations before the Baptists built their own church in 1914.");
        TEXT.put("5201010711","Katy grew around the railroad that arrived in 1895. This marker connects the town's early roads, rice farming and recovery from the 1900 hurricane with its later growth.");
        TEXT.put("5201010663","An interdenominational Sunday school begun in 1898 helped give rise to this congregation. Its 1904 sanctuary was Katy's first church building.");
        TEXT.put("5201012467","Barker's post office began in a store that also served as a saloon. Its story follows a railroad settlement, recovery from the 1900 storm and residents' successful effort to prevent closure in 1978.");
        TEXT.put("5507013777","This family burial ground dates to about 1850. Its inscription records its recognition as a Historic Texas Cemetery in 2004.");
        TEXT.put("5507016356","Pittsville was a thriving prairie trading center by 1860. A railroad built farther south in 1888 helped shift activity toward Fulshear, and Pittsville gradually disappeared by the late 1940s.");
        TEXT.put("5157008999","Originally called Union Chappel Cemetery, this burial ground's earliest recorded burial dates to 1850. A church and school once stood here before the church moved to Fulshear in 1894.");
        TEXT.put("5507018521","Albert and Ethel Herzstein turned business success into philanthropy. Their foundation, established in 1965, supported education, religion, the arts and services for people in need.");
        TEXT.put("5473009375","This marker remembers Nathen Brookshire, who took part in the capture of Bexar in December 1835 and served as a captain in the Texas Army in 1836.");
        TEXT.put("5157008998","Fulshear's story connects an 1824 land grant with the railroad town platted in 1890. The marker also recounts the Fulshear family's ties to horse breeding and racing.");
        TEXT.put("5473009379","Dr. Paul Donigan built this home in 1910. The main floor was on the second level, while the lower level held his medical office and cellar; a wraparound porch defines the house's appearance.");
        TEXT.put("5473009383","This congregation traces its roots to an 1844 church in Pittsville. It moved to Brookshire in 1893 and rebuilt after the destructive storms of 1900 and 1915.");
    }
    static String text(TourEngine.Marker marker) {
        String summary=TEXT.get(marker.id);
        return summary!=null?summary:ReadableHistory.summary(marker.title,marker.county,marker.text,marker.categories);
    }
    static String attribution(String id) {return TEXT.containsKey(id)?"Based on the official marker inscription":"Short guide based on the marker record";}
}
