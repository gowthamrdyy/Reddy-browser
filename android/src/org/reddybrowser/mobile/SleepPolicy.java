package org.reddybrowser.mobile;

/** Two-phase decision. An unknown page is never a discard candidate. */
public final class SleepPolicy {
    private SleepPolicy() {}
    public enum State { ACTIVE, PROTECTED, WAITING, CHECK_DOCUMENT, SLEEP }
    public static State decide(boolean active, boolean restricted, boolean pinned, boolean exempt,
                               boolean transfer, boolean media, boolean editing, boolean busy,
                               long idleMillis, long timeoutMillis, Boolean staticArticle) {
        if(active) return State.ACTIVE;
        if(restricted || pinned || exempt || transfer || media || editing || busy)
            return State.PROTECTED;
        if(timeoutMillis<=0 || idleMillis<timeoutMillis) return State.WAITING;
        if(staticArticle==null) return State.CHECK_DOCUMENT;
        return staticArticle ? State.SLEEP : State.PROTECTED;
    }
    public static final String CHECK =
        "(()=>{try{if(document.readyState!=='complete'||!document.querySelector('article')||"+
        "document.designMode==='on'||document.querySelector('script,iframe,frame,object,embed,audio,video,"+
        "canvas,form,input,textarea,select,button,[contenteditable],[download],dialog'))return false;"+
        "const nodes=document.getElementsByTagName('*');if(nodes.length>2500)return false;"+
        "for(let i=0;i<nodes.length;i++){const e=nodes[i];if(e.shadowRoot||e.localName.includes('-'))return false;"+
        "for(const a of e.attributes)if(a.name.startsWith('on'))return false;}return true}catch{return false}})()";
}
