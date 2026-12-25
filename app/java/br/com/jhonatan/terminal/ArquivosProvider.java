package br.com.jhonatan.terminal;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Mostra a pasta particular do Ubuntu (~) no seletor de arquivos do Android. */
public final class ArquivosProvider extends DocumentsProvider {
    private static final String[] ROOT = {Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE, Root.COLUMN_SUMMARY, Root.COLUMN_FLAGS, Root.COLUMN_ICON};
    private static final String[] DOC = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED};

    @Override public boolean onCreate() { return true; }

    private File base() { return new File(Rootfs.dir(getContext()), "home/" + Rootfs.usuario(getContext())); }

    /** Converte o id em arquivo, sem deixar sair da pasta base. */
    private File file(String id) throws FileNotFoundException {
        try {
            File f = new File(base(), id);
            String b = base().getCanonicalPath(), c = f.getCanonicalPath();
            if (!c.equals(b) && !c.startsWith(b + "/")) throw new FileNotFoundException(id);
            return f;
        } catch (IOException e) {
            throw new FileNotFoundException(id);
        }
    }

    private static String join(String dir, String name) { return dir.equals(".") ? name : dir + "/" + name; }

    private static String mime(File f) {
        if (f.isDirectory()) return Document.MIME_TYPE_DIR;
        String n = f.getName();
        int i = n.lastIndexOf('.');
        String m = i < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(i + 1).toLowerCase());
        return m == null ? "application/octet-stream" : m;
    }

    private void row(MatrixCursor c, String id, File f) {
        int flags = id.equals(".") ? 0 : Document.FLAG_SUPPORTS_DELETE | Document.FLAG_SUPPORTS_RENAME;
        flags |= f.isDirectory() ? Document.FLAG_DIR_SUPPORTS_CREATE : Document.FLAG_SUPPORTS_WRITE;
        c.newRow().add(Document.COLUMN_DOCUMENT_ID, id)
            .add(Document.COLUMN_DISPLAY_NAME, id.equals(".") ? "Terminal" : f.getName())
            .add(Document.COLUMN_MIME_TYPE, mime(f))
            .add(Document.COLUMN_FLAGS, flags)
            .add(Document.COLUMN_SIZE, f.length())
            .add(Document.COLUMN_LAST_MODIFIED, f.lastModified());
    }

    @Override
    public Cursor queryRoots(String[] proj) {
        MatrixCursor c = new MatrixCursor(proj != null ? proj : ROOT);
        if (base().isDirectory())
            c.newRow().add(Root.COLUMN_ROOT_ID, "home").add(Root.COLUMN_DOCUMENT_ID, ".")
                .add(Root.COLUMN_TITLE, "Terminal").add(Root.COLUMN_SUMMARY, "Pasta do Ubuntu")
                .add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE | Root.FLAG_SUPPORTS_IS_CHILD | Root.FLAG_LOCAL_ONLY)
                .add(Root.COLUMN_ICON, R.mipmap.ic_launcher);
        return c;
    }

    @Override
    public Cursor queryDocument(String id, String[] proj) throws FileNotFoundException {
        MatrixCursor c = new MatrixCursor(proj != null ? proj : DOC);
        row(c, id, file(id));
        return c;
    }

    @Override
    public Cursor queryChildDocuments(String id, String[] proj, String sort) throws FileNotFoundException {
        MatrixCursor c = new MatrixCursor(proj != null ? proj : DOC);
        File[] l = file(id).listFiles();
        if (l != null) for (File f : l) if (!f.getName().startsWith(".")) row(c, join(id, f.getName()), f);
        return c;
    }

    @Override
    public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal s) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(id), ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public boolean isChildDocument(String parent, String id) { return parent.equals(".") || id.startsWith(parent + "/"); }

    private static void checar(String nome) throws FileNotFoundException {
        if (nome.isEmpty() || nome.contains("/") || nome.equals(".") || nome.equals("..")) throw new FileNotFoundException(nome);
    }

    @Override
    public String createDocument(String dir, String mime, String nome) throws FileNotFoundException {
        checar(nome);
        File d = file(dir);
        String n = nome;
        for (int i = 2; new File(d, n).exists(); i++) n = i + " " + nome;
        File f = new File(d, n);
        try {
            if (!(Document.MIME_TYPE_DIR.equals(mime) ? f.mkdir() : f.createNewFile())) throw new FileNotFoundException(n);
        } catch (IOException e) {
            throw new FileNotFoundException(n);
        }
        return join(dir, n);
    }

    @Override
    public String renameDocument(String id, String nome) throws FileNotFoundException {
        checar(nome);
        File f = file(id), g = new File(f.getParentFile(), nome);
        if (id.equals(".") || g.exists() || !f.renameTo(g)) throw new FileNotFoundException(nome);
        int i = id.lastIndexOf('/');
        return i < 0 ? nome : id.substring(0, i + 1) + nome;
    }

    @Override
    public void deleteDocument(String id) throws FileNotFoundException {
        if (id.equals(".")) throw new FileNotFoundException(id);
        Rootfs.delete(file(id));
    }
}
