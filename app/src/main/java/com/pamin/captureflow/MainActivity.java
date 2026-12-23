package com.pamin.captureflow;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final int BG=0xFFF5F7FA, WHITE=0xFFFFFFFF, INK=0xFF152D36, MUTED=0xFF536972, TEAL=0xFF166C68, LIGHT=0xFFE5F2EF;
    private LinearLayout root,body,nav;
    private TextView tabHome,tabWeb,tabGallery,status;
    private WebView web;
    private EditText address;
    private String screen="home";
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private boolean webBusy=false;
    private static final int SCREEN=551,OVERLAY=552;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        WebView.enableSlowWholeDocumentDraw();
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        renderShell();handleShare(getIntent());
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleShare(intent);}
    private void handleShare(Intent intent){
        if(Intent.ACTION_SEND.equals(intent.getAction())){
            String shared=intent.getStringExtra(Intent.EXTRA_TEXT);
            if(shared!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("https://[^\\s]+").matcher(shared);if(m.find()){showWeb();load(m.group());}}
        }
    }
    @Override protected void onResume(){super.onResume();if("home".equals(screen)&&status!=null)updateStatus();if("gallery".equals(screen))showGallery();}
    private void renderShell(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=35){android.graphics.Insets system=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(system.left,system.top,system.right,system.bottom);}
            return insets;
        });
        if(Build.VERSION.SDK_INT<35) root.setFitsSystemWindows(false);
        setContentView(root);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(14),dp(20),dp(10));
        TextView logo=txt("◉",24,WHITE,true);logo.setGravity(Gravity.CENTER);logo.setBackground(round(TEAL,dp(13)));header.addView(logo,new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.leftMargin=dp(12);
        brand.addView(txt("CaptureFlow Auto 1.2",21,INK,true));brand.addView(txt("Screenshot studio",12,MUTED,false));header.addView(brand,bp);root.addView(header);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        nav=new LinearLayout(this);nav.setPadding(dp(12),dp(8),dp(12),dp(10));nav.setBackgroundColor(WHITE);
        tabHome=tab("Capture",()->showHome());tabWeb=tab("Web page",()->showWeb());tabGallery=tab("Gallery",()->showGallery());
        root.addView(nav);showHome();
    }
    private TextView tab(String text,Runnable action){TextView t=txt(text,14,MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(5),dp(14),dp(5),dp(14));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);nav.addView(t,lp);t.setOnClickListener(v->action.run());return t;}
    private void select(String current){screen=current;TextView[] tabs={tabHome,tabWeb,tabGallery};String[] names={"home","web","gallery"};
        for(int i=0;i<tabs.length;i++){boolean active=names[i].equals(current);tabs[i].setTextColor(active?TEAL:MUTED);tabs[i].setBackground(active?round(LIGHT,dp(12)):null);}
    }
    private LinearLayout scroller(){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(20),dp(10),dp(20),dp(24));sc.addView(c);body.addView(sc,new LinearLayout.LayoutParams(-1,-1));return c;}
    private TextView txt(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));return t;}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    static GradientDrawable round(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(radius);return g;}
    private void gap(LinearLayout ll,int h){View v=new View(this);ll.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private TextView action(LinearLayout ll,String label,boolean primary,Runnable click){
        TextView t=txt(label,15,primary?WHITE:TEAL,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(14),dp(12),dp(14));t.setBackground(round(primary?TEAL:LIGHT,dp(12)));ll.addView(t,new LinearLayout.LayoutParams(-1,-2));t.setOnClickListener(v->click.run());return t;
    }
    private LinearLayout card(LinearLayout parent,String heading,String description){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(17),dp(17),dp(17),dp(17));l.setBackground(round(WHITE,dp(18)));parent.addView(l,new LinearLayout.LayoutParams(-1,-2));
        l.addView(txt(heading,18,INK,true));gap(l,6);TextView d=txt(description,14,MUTED,false);d.setLineSpacing(dp(2),1);l.addView(d);gap(l,14);return l;
    }
    private void showHome(){body.removeAllViews();select("home");LinearLayout c=scroller();
        c.addView(txt("Capture anything",28,INK,true));gap(c,7);c.addView(txt("Save the screen, a long scroll, or a full web page.",15,MUTED,false));gap(c,19);
        LinearLayout card=card(c,"On-screen capture","Take visible screenshots in another app with a draggable floating button.");
        status=txt("",13,TEAL,true);card.addView(status);gap(card,12);
        action(card,"Start screen capture",true,this::beginCapture);gap(card,8);
        action(card,"Stop capture",false,()->{stopService(new Intent(this,CaptureService.class));ui.postDelayed(this::updateStatus,300);});gap(card,8);action(card,"Test auto-scroll",false,this::showTestPage);gap(c,12);
        LinearLayout longCard=card(c,"Long scrolling screenshot","Enable Auto Scroll, start screen capture, open your page, then long-press the floating button and choose Auto scroll to end.");
        action(longCard,"Enable Auto Scroll",true,()->{if(ScrollAssist.ready()){toast("Auto Scroll is enabled");return;}new AlertDialog.Builder(this).setTitle("Enable Auto Scroll").setMessage("In Accessibility settings, enable CaptureFlow Auto Scroll 1.2. This service only sends swipe gestures after you start auto capture. It does not read your screen text.").setPositiveButton("Open settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Cancel",null).show();});gap(longCard,8);action(longCard,"Enable floating button",false,this::overlayPermission);gap(longCard,8);action(longCard,"Save current long screenshot",false,()->{if(CaptureService.running)startService(new Intent(this,CaptureService.class).setAction(CaptureService.FINISH));else toast("Start screen capture first");});gap(c,12);
        LinearLayout webCard=card(c,"Full web page","Open an HTTPS page in the built-in browser and save the whole page as one image.");
        action(webCard,"Open web browser",false,this::showWeb);gap(c,12);
        TextView note=txt("Images stay on your device in Pictures/CaptureFlow. Protected or private screens may be blocked by Android.",13,MUTED,false);c.addView(note);
        updateStatus();
    }
    private void showTestPage(){
        body.removeAllViews();select("test");
        LinearLayout test=scroller();
        test.addView(txt("Auto-scroll test page",25,INK,true));gap(test,8);
        test.addView(txt("Begin at the top, then long-press the floating button and choose Auto scroll to end. The last card is labeled END OF TEST PAGE.",15,MUTED,false));
        String[] headings={"Planning and preparation","Capture the first view","Discover a longer list","A second set of details","Compare these rows","Continue through the document","Verify another section","Last section"};
        int[] colors={0xFFE5F2EF,0xFFF4E8D4,0xFFE1EAFB,0xFFF5E3E7};
        for(int i=0;i<headings.length;i++){
            gap(test,16);
            LinearLayout panel=card(test,"Section "+(i+1)+" — "+headings[i],"This row is intentionally different from previous rows. Scroll through all eight sections to reach the bottom.");
            panel.setBackground(round(colors[i%colors.length],dp(15)));
            for(int j=1;j<=4;j++){TextView row=txt("Item "+(i*4+j)+"  •  "+headings[i],15,INK,false);row.setPadding(0,dp(9),0,dp(9));panel.addView(row);}
        }
        gap(test,16);TextView end=txt("END OF TEST PAGE",24,WHITE,true);end.setGravity(Gravity.CENTER);end.setPadding(0,dp(38),0,dp(38));end.setBackground(round(0xFF8A267C,dp(15)));test.addView(end);
        ScrollView sv=(ScrollView)test.getParent();
        sv.setOnScrollChangeListener((v,x,y,oldX,oldY)->{if(y>0&&!sv.canScrollVertically(1))android.util.Log.i("CaptureFlowAuto","TEST_BOTTOM_REACHED");});
    }
    private void updateStatus(){if(status!=null)status.setText((CaptureService.running?"●  Capture active":"○  Capture inactive")+"  ·  "+(Settings.canDrawOverlays(this)?"Floating button enabled":"Overlay not enabled"));}
    private void overlayPermission(){
        if(Settings.canDrawOverlays(this)){toast("Floating button permission already enabled");return;}
        new AlertDialog.Builder(this).setTitle("Floating capture button").setMessage("Enable Display over other apps for CaptureFlow in Android settings. The button appears only while screen capture is active.")
            .setPositiveButton("Open settings",(d,w)->{try{startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())),OVERLAY);}catch(Exception e){toast("Open Android Settings > Apps > Special access");}}).setNegativeButton("Cancel",null).show();
    }
    private void beginCapture(){
        if(CaptureService.running){toast("Screen capture is already running");return;}
        if(!Settings.canDrawOverlays(this)){
            new AlertDialog.Builder(this).setTitle("Start screen capture").setMessage("Allow the floating button, or continue using notification controls. Android will ask for screen-sharing permission.")
              .setPositiveButton("Enable button",(d,w)->overlayPermission()).setNeutralButton("Continue", (d,w)->requestProjection()).setNegativeButton("Cancel",null).show();
        } else requestProjection();
    }
    private void requestProjection(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},553);return;
        }
        askProjection();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==553){
        if(results.length>0&&results[0]!=PackageManager.PERMISSION_GRANTED&&!Settings.canDrawOverlays(this)){toast("Enable the floating button or notifications first.");return;}askProjection();}}
    private void askProjection(){
        MediaProjectionManager m=getSystemService(MediaProjectionManager.class);
        Intent intent=Build.VERSION.SDK_INT>=34?m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()):m.createScreenCaptureIntent();
        startActivityForResult(intent,SCREEN);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(request==SCREEN&&result==RESULT_OK&&data!=null){
            Intent s=new Intent(this,CaptureService.class).setAction(CaptureService.START).putExtra("code",result).putExtra("data",data);
            startForegroundService(s);ui.postDelayed(()->{if("home".equals(screen))updateStatus();},1000);
        }else if(request==OVERLAY)updateStatus();
    }
    private void showWeb(){
        body.removeAllViews();select("web");body.setPadding(0,0,0,0);
        LinearLayout top=new LinearLayout(this);top.setPadding(dp(12),dp(6),dp(12),dp(6));top.setGravity(Gravity.CENTER_VERTICAL);
        address=new EditText(this);address.setSingleLine(true);address.setTextSize(14);address.setHint("Enter HTTPS address");address.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_CLASS_TEXT);address.setPadding(dp(12),dp(10),dp(12),dp(10));address.setBackground(round(WHITE,dp(12)));
        top.addView(address,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView go=txt("Go",15,TEAL,true);go.setPadding(dp(15),dp(12),dp(6),dp(12));top.addView(go);go.setOnClickListener(v->load(address.getText().toString()));
        address.setOnEditorActionListener((v,id,event)->{load(address.getText().toString());return true;});
        body.addView(top);
        LinearLayout bar=new LinearLayout(this);bar.setPadding(dp(12),0,dp(12),dp(8));
        TextView back=txt("‹ Back",14,TEAL,true);back.setPadding(dp(12),dp(11),dp(12),dp(11));bar.addView(back);back.setOnClickListener(v->{if(web!=null&&web.canGoBack())web.goBack();});
        TextView full=txt("Save full page",15,WHITE,true);full.setGravity(Gravity.CENTER);full.setBackground(round(TEAL,dp(11)));full.setPadding(dp(10),dp(10),dp(10),dp(10));bar.addView(full,new LinearLayout.LayoutParams(0,-2,1));full.setOnClickListener(v->captureWeb());
        body.addView(bar);
        if(web==null){
            web=new WebView(this);web.setBackgroundColor(WHITE);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
            web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            web.getSettings().setBuiltInZoomControls(true);web.getSettings().setDisplayZoomControls(false);web.getSettings().setUseWideViewPort(true);web.getSettings().setLoadWithOverviewMode(true);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !"https".equalsIgnoreCase(request.getUrl().getScheme());}
                @Override public void onPageFinished(WebView view,String url){if("web".equals(screen)&&url.startsWith("https://"))address.setText(url);}
            });
            web.loadDataWithBaseURL(null,"<html><body style='font-family:sans-serif;padding:32px;color:#152D36;background:#f5f7fa'><h2>Open a web page</h2><p>Enter an HTTPS URL above, then tap Save full page.</p></body></html>","text/html","UTF-8",null);
        } else if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);
        body.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        if(web.getUrl()!=null&&web.getUrl().startsWith("https://"))address.setText(web.getUrl());
    }
    private void load(String input){String url=input.trim();if(url.isEmpty())return;if(!url.contains("://"))url="https://"+url;
        Uri uri=Uri.parse(url);if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null){toast("Use a valid HTTPS web address");return;}
        web.loadUrl(url);address.setText(url);getSystemService(InputMethodManager.class).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();
    }
    private void captureWeb(){
        if(webBusy||web==null||web.getWidth()==0||web.getUrl()==null||!web.getUrl().startsWith("https://")){toast("Open a web page first");return;}
        if(web.getProgress()<100){toast("Wait until the page finishes loading");return;}
        webBusy=true;
        final WebView target=web;final int width=target.getWidth(),originalHeight=target.getHeight(),sx=target.getScrollX(),sy=target.getScrollY();
        final long raw=Math.max(originalHeight,Math.round(target.getContentHeight()*target.getScale()));
        final int height=(int)Math.min(raw,24000);
        final double scale=Math.min(1.0,Math.sqrt(18000000.0/((double)width*height)));
        try{
            // Lay out the page at capture height, then paint it into a capped bitmap.
            target.scrollTo(0,0);target.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));target.layout(0,0,width,height);
            target.postDelayed(()->{
                Bitmap image=null;
                try{
                    target.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));target.layout(0,0,width,height);
                    image=Bitmap.createBitmap(Math.max(1,(int)(width*scale)),Math.max(1,(int)(height*scale)),Bitmap.Config.ARGB_8888);
                    Canvas canvas=new Canvas(image);canvas.drawColor(Color.WHITE);canvas.scale((float)scale,(float)scale);target.draw(canvas);
                    Bitmap ready=image;image=null;
                    io.execute(()->{try{Shots.save(this,ready,"Web");runOnUiThread(()->toast(raw>height?"Page saved (first 24,000 pixels)":"Full page saved to Pictures/CaptureFlow"));}
                        catch(Exception e){runOnUiThread(()->toast("Could not save web screenshot"));}finally{ready.recycle();}});
                }catch(Exception|OutOfMemoryError e){if(image!=null)image.recycle();toast("Page too large. Try a shorter page.");}
                finally{target.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(originalHeight,View.MeasureSpec.EXACTLY));target.layout(0,0,width,originalHeight);target.requestLayout();target.scrollTo(sx,sy);webBusy=false;}
            },400);
        }catch(Exception e){webBusy=false;toast("Page capture failed");}
    }
    private void showGallery(){
        body.removeAllViews();select("gallery");LinearLayout c=scroller();c.addView(txt("Your screenshots",26,INK,true));gap(c,6);c.addView(txt("Saved locally in Pictures/CaptureFlow",14,MUTED,false));gap(c,18);
        ArrayList<Uri> list=Shots.list(this);
        if(list.isEmpty()){LinearLayout empty=card(c,"No captures yet","Capture your screen or save a web page to see it here.");action(empty,"Start capturing",true,this::showHome);return;}
        for(Uri uri:list){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(dp(12),dp(12),dp(12),dp(12));row.setBackground(round(WHITE,dp(15)));c.addView(row,new LinearLayout.LayoutParams(-1,-2));gap(c,10);
            ImageView preview=new ImageView(this);preview.setBackgroundColor(LIGHT);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);row.addView(preview,new LinearLayout.LayoutParams(dp(84),dp(86)));
            LinearLayout right=new LinearLayout(this);right.setOrientation(LinearLayout.VERTICAL);right.setPadding(dp(12),0,0,0);row.addView(right,new LinearLayout.LayoutParams(0,-2,1));
            TextView name=txt("Screenshot",16,INK,true);right.addView(name);gap(right,6);
            TextView sub=txt("Tap to open, crop or share",13,MUTED,false);right.addView(sub);
            row.setOnClickListener(v->openShot(uri));
            io.execute(()->{try(BitmapHandle handle=new BitmapHandle(Shots.read(this,uri,350))){
                Bitmap b=handle.take();String n="Screenshot";
                try(android.database.Cursor cursor=getContentResolver().query(uri,new String[]{android.provider.MediaStore.Images.Media.DISPLAY_NAME},null,null,null)){if(cursor!=null&&cursor.moveToFirst())n=cursor.getString(0).replace("CaptureFlow_","").replace(".png","");}
                final String label=n;runOnUiThread(()->{preview.setImageBitmap(b);name.setText(label);});
            }catch(Exception ignored){runOnUiThread(()->sub.setText("Image no longer available"));}});
        }
    }
    private void openShot(Uri uri){
        new AlertDialog.Builder(this).setTitle("Screenshot").setItems(new String[]{"View full image","Share image","Crop and save copy","Delete"},(d,which)->{
            if(which==0){Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"image/png").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivity(i);}catch(Exception e){toast("No image viewer available");}}
            if(which==1){Intent i=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Screenshot",uri));startActivity(Intent.createChooser(i,"Share screenshot"));}
            if(which==2)crop(uri);
            if(which==3)new AlertDialog.Builder(this).setTitle("Delete screenshot?").setMessage("This removes the saved image from your phone.").setPositiveButton("Delete",(dd,w)->{try{Shots.delete(this,uri);showGallery();}catch(Exception e){toast("Could not delete image");}}).setNegativeButton("Cancel",null).show();
        }).show();
    }
    private void crop(Uri uri){
        toast("Loading image...");
        io.execute(()->{try{Bitmap source=Shots.read(this,uri,24000);runOnUiThread(()->cropDialog(source));}catch(Exception e){runOnUiThread(()->toast("Could not open screenshot"));}});
    }
    private void cropDialog(Bitmap source){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(14),dp(8),dp(14),dp(12));
        l.addView(txt("Adjust the four edges, then save a new image.",14,MUTED,false));gap(l,8);
        CropView view=new CropView(this,source);l.addView(view,new LinearLayout.LayoutParams(-1,dp(240)));
        String[] names={"Left","Top","Right","Bottom"};
        for(int i=0;i<4;i++){final int edge=i;LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);TextView label=txt(names[i],13,INK,true);row.addView(label,new LinearLayout.LayoutParams(dp(62),-2));SeekBar bar=new SeekBar(this);bar.setMax(90);row.addView(bar,new LinearLayout.LayoutParams(0,-2,1));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int value,boolean user){view.setEdge(edge,value/100f);}});l.addView(row);}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Crop screenshot").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save copy",null).create();
        dialog.setOnDismissListener(d->{if(!view.saving)source.recycle();});
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{view.saving=true;dialog.dismiss();io.execute(()->{Bitmap result=null;try{Rect r=view.cropRect();result=Bitmap.createBitmap(source,r.left,r.top,r.width(),r.height());Shots.save(this,result,"Crop");runOnUiThread(()->{toast("Cropped copy saved");showGallery();});}catch(Exception e){runOnUiThread(()->toast("Crop failed"));}finally{if(result!=null&&result!=source)result.recycle();source.recycle();}});}));
        dialog.show();
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    @Override public void onBackPressed(){if("web".equals(screen)&&web!=null&&web.canGoBack()){web.goBack();return;}if(!"home".equals(screen)){showHome();return;}super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);web.destroy();}io.shutdown();super.onDestroy();}
    private static final class BitmapHandle implements AutoCloseable{Bitmap b;BitmapHandle(Bitmap b){this.b=b;}Bitmap take(){Bitmap t=b;b=null;return t;}public void close(){if(b!=null)b.recycle();}}
    private static final class CropView extends View{
        final Bitmap image;final Paint paint=new Paint(3);final float[] edges=new float[4];boolean saving;
        CropView(Context c,Bitmap image){super(c);this.image=image;}
        void setEdge(int e,float value){edges[e]=Math.min(value,.95f-edges[(e+2)%4]);invalidate();}
        Rect cropRect(){int w=image.getWidth(),h=image.getHeight();int l=(int)(edges[0]*w),t=(int)(edges[1]*h),r=Math.max(l+1,(int)((1-edges[2])*w)),b=Math.max(t+1,(int)((1-edges[3])*h));return new Rect(l,t,r,b);}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);if(image.isRecycled())return;float s=Math.min((float)getWidth()/image.getWidth(),(float)getHeight()/image.getHeight());float w=image.getWidth()*s,h=image.getHeight()*s,x=(getWidth()-w)/2,y=(getHeight()-h)/2;
            RectF full=new RectF(x,y,x+w,y+h);paint.setColor(Color.WHITE);canvas.drawBitmap(image,null,full,paint);
            Rect r=cropRect();RectF crop=new RectF(x+r.left*s,y+r.top*s,x+r.right*s,y+r.bottom*s);
            canvas.save();canvas.clipOutRect(crop);paint.setColor(0xAA152D36);canvas.drawRect(full,paint);canvas.restore();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);paint.setColor(0xFF24B6A9);canvas.drawRect(crop,paint);paint.setStyle(Paint.Style.FILL);
        }
    }
}
