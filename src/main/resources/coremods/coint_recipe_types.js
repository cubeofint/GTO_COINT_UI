function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');

    return {
        'coint_recipe_types': {
            'target': {
                'type': 'CLASS',
                'name': 'com.gregtechceu.gtceu.common.data.GTRecipeTypes'
            },
            'transformer': function (classNode) {
                var found = null;
                for (var i = 0; i < classNode.methods.size(); i++) {
                    var method = classNode.methods.get(i);
                    if (method.name === 'init' && method.desc === '()V') {
                        if (found !== null) {
                            throw new Error('Multiple GTRecipeTypes#init()V methods found');
                        }
                        found = method;
                    }
                }
                if (found === null) {
                    throw new Error('Required method not found: GTRecipeTypes#init()V');
                }

                found.instructions.insertBefore(
                    found.instructions.getFirst(),
                    new MethodInsnNode(
                        Opcodes.INVOKESTATIC,
                        'com/coint/recipes/CointRecipeTypes',
                        'registerEarly',
                        '()V',
                        false
                    )
                );
                print('[COINT] recipe-type registration hook installed into GTRecipeTypes#init()V');
                return classNode;
            }
        }
    };
}
