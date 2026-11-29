from PIL import Image
im=Image.open('branding/icon-1024.png').convert('RGBA')
assert im.width==im.height and im.width>=512,'icon must be a square PNG, at least 512px'
im.resize((512,512),Image.LANCZOS).save('winapp/assets/icon-512.png')
im.save('winapp/assets/icon.ico',sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
print('windows icon replaced')
