package dylan.islet.guide;

//everything the guide screen reads, built once off the main thread
public record Book(Doc doc, Library lib, Search search) {
}
